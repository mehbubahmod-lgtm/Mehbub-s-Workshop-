package com.example.data.music

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.PsyModel
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure-Android + pure-Java (jump3r LAME) converter that extracts the audio track from any
 * MediaExtractor/MediaCodec-supported container (M4A, MP4 long video, WebM, Opus, Ogg, AAC, etc.)
 * and encodes it directly to a real CBR MP3 file with constant low memory usage and no native .so libs.
 */
object AudioToMp3Converter {

    private const val DEFAULT_BITRATE_KBPS = 128
    private const val DECODE_TIMEOUT_US = 10_000L
    private const val CHUNK_SAMPLES = 4096

    suspend fun convertToMp3(
        inputFile: File,
        outputFile: File,
        bitrateKbps: Int = DEFAULT_BITRATE_KBPS,
        onProgress: (Float) -> Unit = {},
    ): Result<File> = runCatching {
        require(inputFile.exists() && inputFile.length() > 0L) {
            "ইনপুট অডিও ফাইল পাওয়া যায়নি"
        }

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var lame: Lame? = null
        var gfp: LameGlobalFlags? = null
        var outputStream: BufferedOutputStream? = null

        try {
            extractor.setDataSource(inputFile.absolutePath)

            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }

            if (audioTrackIndex < 0 || trackFormat == null) {
                throw IllegalStateException("ভিডিও/অডিও ফাইলে কোনো অডিও ট্র্যাক পাওয়া যায়নি")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("অডিও ফরম্যাট শনাক্ত করা যায়নি")

            val durationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                trackFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(0L)
            } else {
                0L
            }

            var sampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                44100
            }
            var channelCount = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                2
            }
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && trackFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                pcmEncoding = trackFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            }

            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(trackFormat, null, null, 0)
            decoder.start()

            outputStream = BufferedOutputStream(FileOutputStream(outputFile), 64 * 1024)

            val bufferInfo = MediaCodec.BufferInfo()
            var isInputEos = false
            var isOutputEos = false
            var encoderInitialized = false

            var leftBuf = IntArray(CHUNK_SAMPLES)
            var rightBuf = IntArray(CHUNK_SAMPLES)
            var mp3Buf = ByteArray(max(16384, (1.25 * CHUNK_SAMPLES + 7200).toInt()))
            var lastReportedProgress = -1f

            fun ensureEncoderReady() {
                if (encoderInitialized) return
                val outChannels = if (channelCount == 1) 1 else 2
                val safeSampleRate = normalizeSampleRate(sampleRate)
                val (instance, flags) = createLame(
                    inSampleRate = sampleRate,
                    outSampleRate = safeSampleRate,
                    channels = outChannels,
                    bitrateKbps = bitrateKbps,
                )
                lame = instance
                gfp = flags
                encoderInitialized = true
            }

            while (!isOutputEos) {
                currentCoroutineContext().ensureActive()

                if (!isInputEos) {
                    val inputIndex = decoder.dequeueInputBuffer(DECODE_TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            inputBuffer.clear()
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                isInputEos = true
                            } else {
                                decoder.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    sampleSize,
                                    extractor.sampleTime.coerceAtLeast(0L),
                                    0,
                                )
                                extractor.advance()
                            }
                        }
                    }
                }

                val outputIndex = decoder.dequeueOutputBuffer(bufferInfo, DECODE_TIMEOUT_US)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = decoder.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    outputIndex >= 0 -> {
                        val outBuffer = decoder.getOutputBuffer(outputIndex)
                        if (bufferInfo.size > 0 && outBuffer != null) {
                            ensureEncoderReady()
                            val activeLame = lame!!
                            val activeGfp = gfp!!
                            val outChannels = activeGfp.num_channels

                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            outBuffer.order(ByteOrder.LITTLE_ENDIAN)

                            val isFloat = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
                            val bytesPerSample = if (isFloat) 4 else 2
                            val totalFrames = bufferInfo.size / (bytesPerSample * channelCount)

                            var framesRemaining = totalFrames
                            while (framesRemaining > 0) {
                                val batch = minOf(framesRemaining, CHUNK_SAMPLES)
                                if (leftBuf.size < batch) {
                                    leftBuf = IntArray(batch)
                                    rightBuf = IntArray(batch)
                                    mp3Buf = ByteArray(max(mp3Buf.size, (1.25 * batch + 7200).toInt()))
                                }

                                if (isFloat) {
                                    for (i in 0 until batch) {
                                        val s0 = (outBuffer.float.coerceIn(-1f, 1f) * 32767f).roundToInt()
                                        leftBuf[i] = s0 shl 16
                                        if (channelCount >= 2) {
                                            val s1 = (outBuffer.float.coerceIn(-1f, 1f) * 32767f).roundToInt()
                                            rightBuf[i] = s1 shl 16
                                            // Discard extra surround channels if > 2
                                            for (ch in 2 until channelCount) outBuffer.float
                                        } else {
                                            rightBuf[i] = leftBuf[i]
                                        }
                                    }
                                } else {
                                    for (i in 0 until batch) {
                                        val s0 = outBuffer.short.toInt()
                                        leftBuf[i] = s0 shl 16
                                        if (channelCount >= 2) {
                                            val s1 = outBuffer.short.toInt()
                                            rightBuf[i] = s1 shl 16
                                            for (ch in 2 until channelCount) outBuffer.short
                                        } else {
                                            rightBuf[i] = leftBuf[i]
                                        }
                                    }
                                }

                                val encoded = activeLame.lame_encode_buffer_int(
                                    activeGfp,
                                    leftBuf,
                                    if (outChannels == 1) leftBuf else rightBuf,
                                    batch,
                                    mp3Buf,
                                    0,
                                    mp3Buf.size,
                                )
                                if (encoded > 0) {
                                    outputStream.write(mp3Buf, 0, encoded)
                                }
                                framesRemaining -= batch
                            }

                            if (durationUs > 0L) {
                                val pct = (bufferInfo.presentationTimeUs.toFloat() / durationUs.toFloat())
                                    .coerceIn(0f, 0.99f)
                                if (pct - lastReportedProgress >= 0.01f) {
                                    lastReportedProgress = pct
                                    onProgress(pct)
                                }
                            }
                        }

                        decoder.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            isOutputEos = true
                        }
                    }
                }
            }

            if (encoderInitialized && lame != null && gfp != null) {
                val flushed = lame!!.lame_encode_flush(gfp!!, mp3Buf, 0, mp3Buf.size)
                if (flushed > 0) {
                    outputStream.write(mp3Buf, 0, flushed)
                }
            }

            outputStream.flush()
            outputStream.close()
            outputStream = null

            if (!outputFile.exists() || outputFile.length() <= 0L) {
                throw IllegalStateException("MP3 ফাইল তৈরি করা যায়নি")
            }

            onProgress(1f)
            outputFile
        } catch (t: Throwable) {
            runCatching { outputStream?.close() }
            outputFile.delete()
            if (t is kotlinx.coroutines.CancellationException) throw t
            throw t
        } finally {
            runCatching { outputStream?.close() }
            runCatching {
                if (lame != null && gfp != null) {
                    lame!!.lame_close(gfp!!)
                }
            }
            runCatching {
                codec?.stop()
                codec?.release()
            }
            runCatching { extractor.release() }
        }
    }

    private fun normalizeSampleRate(rate: Int): Int {
        // Standard MPEG-1/2 sample rates supported cleanly by all MP3 players
        return when (rate) {
            8000, 11025, 12000, 16000, 22050, 24000, 32000, 44100, 48000 -> rate
            else -> if (rate >= 44100) 44100 else 22050
        }
    }

    internal fun createLame(
        inSampleRate: Int,
        outSampleRate: Int,
        channels: Int,
        bitrateKbps: Int,
    ): Pair<Lame, LameGlobalFlags> {
        val ga = GainAnalysis()
        val bs = BitStream()
        val p = Presets()
        val qupvt = QuantizePVT()
        val qu = Quantize()
        val vbr = VBRTag()
        val ver = Version()
        val id3 = ID3Tag()
        val mpg = MPGLib()
        val res = Reservoir()
        val tk = Takehiro()
        val psy = PsyModel()
        val intf = Interface()
        val common = Common()
        val lame = Lame()

        intf.setModules(vbr, common)
        mpg.setModules(intf, common)
        lame.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg)
        bs.setModules(ga, mpg, ver, vbr)
        id3.setModules(bs, ver)
        p.setModules(lame)
        qu.setModules(bs, res, qupvt, tk)
        qupvt.setModules(tk, res, psy)
        res.setModules(bs)
        tk.setModules(qupvt)
        vbr.setModules(lame, bs, ver)

        val gfp = lame.lame_init()
        gfp.in_samplerate = inSampleRate
        gfp.out_samplerate = outSampleRate
        gfp.num_channels = channels
        gfp.mode = if (channels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
        gfp.brate = bitrateKbps
        // Quality 5 balances fast mobile encoding speed (even for long videos) with clean sound.
        gfp.quality = 5
        gfp.VBR = VbrMode.vbr_off
        gfp.bWriteVbrTag = false
        gfp.write_id3tag_automatic = false
        val initCode = lame.lame_init_params(gfp)
        if (initCode < 0) {
            throw IllegalStateException("MP3 এনকোডার চালু করা যায়নি (কোড $initCode)")
        }
        return lame to gfp
    }
}
