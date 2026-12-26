package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `display refresh rate helper retrieves valid refresh rate info`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val info = com.example.ui.util.DisplayRefreshRateHelper.getDisplayRefreshRateInfo(context)
    assertTrue("Refresh rate must be positive", info.currentRefreshRate > 0f)
    assertTrue("Max supported refresh rate must be at least min", info.maxSupportedRefreshRate >= info.minSupportedRefreshRate)
  }

  @Test
  fun `prayer times calculator computes valid 5 daily prayer times`() {
    val result = com.example.data.prayer.PrayerTimesCalculator.calculate(
      location = com.example.data.prayer.PrayerTimesCalculator.defaultLocation,
    )
    val primaryWakt = result.items.filter { it.isPrimaryWakt }
    assertTrue("Must have at least 5 daily prayers", primaryWakt.size >= 5)
    assertTrue("Next prayer should be present", result.nextWakt != null)
    org.junit.Assert.assertFalse("Default Asr method should be Shafi'i", result.isHanafiAsr)
    assertTrue("Next prayer end time must not be blank", result.nextWakt!!.formattedEndTime12hBn.isNotBlank())
    assertTrue("Next starts-in text must not be blank", result.nextStartsInBn.isNotBlank())
    assertTrue("Sahri end time must not be blank", result.sahrEndTimeBn.isNotBlank())
    assertTrue("Iftar time must not be blank", result.iftarTimeBn.isNotBlank())
    assertTrue("Countdown text must not be blank", result.countdownTextBn.isNotBlank())

    val parisLoc = com.example.data.prayer.PrayerLocation(
      id = "le_mee",
      nameBn = "Le Mée-sur-Seine",
      nameEn = "Le Mée-sur-Seine",
      latitude = 48.537,
      longitude = 2.632,
      timeZoneId = "Europe/Paris",
    )
    for (loc in listOf(com.example.data.prayer.PrayerTimesCalculator.defaultLocation, parisLoc)) {
      val dec25 = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone(loc.timeZoneId)).apply {
        set(2026, java.util.Calendar.DECEMBER, 25, 11, 0, 0)
      }
      val shafii = com.example.data.prayer.PrayerTimesCalculator.calculate(loc, dec25, isHanafiAsr = false)
      val hanafi = com.example.data.prayer.PrayerTimesCalculator.calculate(loc, dec25, isHanafiAsr = true)
      val mapS = shafii.items.associateBy { it.id }
      val mapH = hanafi.items.associateBy { it.id }
      val fajr = mapS.getValue("fajr").timeMinutes
      val sunrise = mapS.getValue("sunrise").timeMinutes
      val dhuhr = mapS.getValue("dhuhr").timeMinutes
      val asrShafii = mapS.getValue("asr").timeMinutes
      val asrHanafi = mapH.getValue("asr").timeMinutes
      val maghrib = mapS.getValue("maghrib").timeMinutes
      val isha = mapS.getValue("isha").timeMinutes
      assertTrue("${loc.nameEn}: fajr ($fajr) < sunrise ($sunrise)", fajr < sunrise)
      assertTrue("${loc.nameEn}: sunrise ($sunrise) < dhuhr ($dhuhr)", sunrise < dhuhr)
      assertTrue("${loc.nameEn}: dhuhr ($dhuhr) < asrShafii ($asrShafii)", dhuhr < asrShafii)
      assertTrue("${loc.nameEn}: asrShafii ($asrShafii) < asrHanafi ($asrHanafi)", asrShafii < asrHanafi)
      assertTrue("${loc.nameEn}: asrHanafi ($asrHanafi) < maghrib ($maghrib)", asrHanafi < maghrib)
      assertTrue("${loc.nameEn}: maghrib ($maghrib) < isha ($isha)", maghrib < isha)
    }

    // Verify Melun at 19:31 on Dec 25, 2026 shows Isha as the CURRENT active wakt (not Fajr)
    val melunEvening = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Paris")).apply {
      set(2026, java.util.Calendar.DECEMBER, 25, 19, 31, 0)
    }
    val melunResult = com.example.data.prayer.PrayerTimesCalculator.calculate(
      location = parisLoc,
      calendar = melunEvening,
      isHanafiAsr = false,
      method = com.example.data.prayer.PrayerCalculationMethod.AUTO,
    )
    org.junit.Assert.assertEquals(com.example.data.prayer.PrayerCalculationMethod.UOIF, melunResult.effectiveMethod)
    org.junit.Assert.assertEquals("isha", melunResult.currentWakt?.id)
    org.junit.Assert.assertEquals("fajr", melunResult.nextWakt?.id)
    assertTrue("Active Isha must have remaining text", melunResult.currentRemainingEn.isNotBlank())
    org.junit.Assert.assertEquals(
      com.example.data.prayer.PrayerCalculationMethod.KARACHI,
      com.example.data.prayer.PrayerCalculationMethod.resolveFor("Asia/Dhaka"),
    )
  }

  @Test
  fun `prayer location search service round-trips json and validates custom coordinates`() {
    val sample = com.example.data.prayer.PrayerLocation(
      id = "om_99",
      nameBn = "Le Mée-sur-Seine",
      nameEn = "Le Mée-sur-Seine, Île-de-France, France",
      latitude = 48.537,
      longitude = 2.632,
      timeZoneId = "Europe/Paris",
      isAutoGps = false,
    )
    val encoded = com.example.data.prayer.PrayerLocationSearchService.encodeLocationJson(sample)
    val decoded = com.example.data.prayer.PrayerLocationSearchService.decodeLocationJson(encoded)
    org.junit.Assert.assertEquals(sample, decoded)

    val customValid = com.example.data.prayer.PrayerLocationSearchService.buildCustomLocation(
      name = "My Town",
      latitudeText = "48.537",
      longitudeText = "2.632",
      timeZoneId = "Europe/Paris",
    )
    assertTrue("Custom valid location must be created", customValid != null)
    org.junit.Assert.assertEquals("Europe/Paris", customValid!!.timeZoneId)

    val customInvalid = com.example.data.prayer.PrayerLocationSearchService.buildCustomLocation(
      name = "Bad",
      latitudeText = "99.0",
      longitudeText = "2.0",
      timeZoneId = "Europe/Paris",
    )
    org.junit.Assert.assertNull("Latitude > 90 must be rejected", customInvalid)
  }

  @Test
  fun `youtube audio extractor parses standard, short, music, and shared youtube links`() {
    val cases = listOf(
      "https://www.youtube.com/watch?v=dQw4w9WgXcQ" to "dQw4w9WgXcQ",
      "https://youtu.be/dQw4w9WgXcQ?si=abcdef123" to "dQw4w9WgXcQ",
      "https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RD1" to "dQw4w9WgXcQ",
      "https://www.youtube.com/shorts/dQw4w9WgXcQ" to "dQw4w9WgXcQ",
      "Listen to this song https://youtu.be/dQw4w9WgXcQ?t=12" to "dQw4w9WgXcQ",
    )
    for ((input, expectedId) in cases) {
      assertTrue("Expected YouTube URL for $input", com.example.data.music.YouTubeAudioExtractor.isYouTubeUrl(input))
      org.junit.Assert.assertEquals(
        expectedId,
        com.example.data.music.YouTubeAudioExtractor.extractYouTubeVideoId(input),
      )
    }

    val nonYouTube = "https://archive.org/download/sample/song.mp3"
    org.junit.Assert.assertFalse(com.example.data.music.YouTubeAudioExtractor.isYouTubeUrl(nonYouTube))
    org.junit.Assert.assertNull(com.example.data.music.YouTubeAudioExtractor.extractYouTubeVideoId(nonYouTube))

    val clenUrl = "https://rr1---sn.googlevideo.com/videoplayback?itag=140&clen=4567890&mime=audio%2Fmp4"
    org.junit.Assert.assertEquals(
      4567890L,
      com.example.data.music.YouTubeAudioExtractor.extractContentLengthFromUrl(clenUrl),
    )
  }

  @Test
  fun `jump3r lame encoder produces valid mp3 frames from pcm samples`() {
    val (lame, gfp) = com.example.data.music.AudioToMp3Converter.createLame(
      inSampleRate = 44100,
      outSampleRate = 44100,
      channels = 2,
      bitrateKbps = 128,
    )
    val sampleCount = 4096
    val left = IntArray(sampleCount) { i -> (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / 44100.0) * 16000.0).toInt() shl 16 }
    val right = left.copyOf()
    val mp3Buf = ByteArray(16384)
    val out = java.io.ByteArrayOutputStream()

    val encoded = lame.lame_encode_buffer_int(gfp, left, right, sampleCount, mp3Buf, 0, mp3Buf.size)
    if (encoded > 0) out.write(mp3Buf, 0, encoded)
    val flushed = lame.lame_encode_flush(gfp, mp3Buf, 0, mp3Buf.size)
    if (flushed > 0) out.write(mp3Buf, 0, flushed)
    lame.lame_close(gfp)

    val bytes = out.toByteArray()
    assertTrue("Expected non-empty MP3 output", bytes.size > 100)
    // Verify MPEG Layer III frame sync header (0xFF followed by 0xE0..0xFF mask)
    val first = bytes[0].toInt() and 0xFF
    val second = bytes[1].toInt() and 0xFF
    org.junit.Assert.assertEquals(0xFF, first)
    assertTrue("Expected MP3 sync bits, got 0x${second.toString(16)}", (second and 0xE0) == 0xE0)
  }

  @Test
  fun `media metadata helper parses exif dms, iso6709 video location, and duration`() {
    val lat = com.example.data.media.MediaMetadataHelper.parseExifRationalCoordinate(
      "23/1,48/1,3708/100",
      "N",
    )
    val lon = com.example.data.media.MediaMetadataHelper.parseExifRationalCoordinate(
      "90/1,24/1,4500/100",
      "E",
    )
    org.junit.Assert.assertNotNull(lat)
    org.junit.Assert.assertNotNull(lon)
    org.junit.Assert.assertEquals(23.8103, lat!!, 0.001)
    org.junit.Assert.assertEquals(90.4125, lon!!, 0.001)

    val isoLoc = com.example.data.media.MediaMetadataHelper.parseIso6709Location("+23.8103+090.4125/")
    org.junit.Assert.assertNotNull(isoLoc)
    org.junit.Assert.assertEquals(23.8103, isoLoc!!.first, 0.0001)
    org.junit.Assert.assertEquals(90.4125, isoLoc.second, 0.0001)

    val formattedCoords = com.example.data.media.MediaMetadataHelper.formatCoordinates(23.8103, 90.4125)
    org.junit.Assert.assertTrue(formattedCoords.contains("N") && formattedCoords.contains("E"))

    org.junit.Assert.assertEquals("0:34", com.example.data.media.MediaMetadataHelper.formatDuration(34_000L))
    org.junit.Assert.assertEquals("1:02:05", com.example.data.media.MediaMetadataHelper.formatDuration(3_725_000L))
  }

  @Test
  fun `device folder auto-save manager handles json, media filtering, and dedup keys`() {
    val folders = listOf(
      com.example.data.media.WatchedMediaFolder(
        treeUri = "content://com.android.externalstorage.documents/tree/primary%3ADCIM%2FCamera",
        displayName = "Camera",
        autoSaveEnabled = true,
        lastSyncedAt = 1_700_000_000_000L,
        savedCount = 42,
        deviceItemCount = 45,
      ),
      com.example.data.media.WatchedMediaFolder(
        treeUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload",
        displayName = "Download",
        autoSaveEnabled = false,
        lastSyncedAt = null,
        savedCount = 5,
        deviceItemCount = 8,
      ),
    )

    val encoded = com.example.data.media.DeviceFolderAutoSaveManager.encodeFoldersJson(folders)
    val decoded = com.example.data.media.DeviceFolderAutoSaveManager.decodeFoldersJson(encoded)
    org.junit.Assert.assertEquals(folders, decoded)

    assertTrue(com.example.data.media.DeviceFolderAutoSaveManager.isMediaDocument("IMG_001.JPG", "image/jpeg"))
    assertTrue(com.example.data.media.DeviceFolderAutoSaveManager.isMediaDocument("clip.mp4", "application/octet-stream"))
    org.junit.Assert.assertFalse(com.example.data.media.DeviceFolderAutoSaveManager.isMediaDocument("notes.pdf", "application/pdf"))

    org.junit.Assert.assertEquals(
      "Camera",
      com.example.data.media.DeviceFolderAutoSaveManager.fallbackFolderNameFromDocId("primary:DCIM/Camera"),
    )
    org.junit.Assert.assertEquals(
      "doc1|1024|500",
      com.example.data.media.DeviceFolderAutoSaveManager.buildSourceKey("doc1", 1024L, 500L),
    )
  }

  @Test
  fun `media deduplicator groups identical files and recommends keeping starred or oldest`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dir = java.io.File(context.cacheDir, "dedup_test_${System.currentTimeMillis()}").apply { mkdirs() }
    try {
      val contentA = "identical-photo-bytes-1234567890".toByteArray()
      val contentB = "different-photo-bytes-0987654321".toByteArray()
      val f1 = java.io.File(dir, "a1.jpg").apply { writeBytes(contentA) }
      val f2 = java.io.File(dir, "a2.jpg").apply { writeBytes(contentA) }
      val f3 = java.io.File(dir, "b1.jpg").apply { writeBytes(contentB) }

      val items = listOf(
        com.example.data.local.DriveItemEntity(
          id = 1L, name = "a1.jpg", mimeType = "image/jpeg", fileType = "image",
          sizeBytes = f1.length(), localPath = f1.absolutePath, isStarred = false, createdAt = 100L,
        ),
        com.example.data.local.DriveItemEntity(
          id = 2L, name = "a2.jpg", mimeType = "image/jpeg", fileType = "image",
          sizeBytes = f2.length(), localPath = f2.absolutePath, isStarred = true, createdAt = 200L,
        ),
        com.example.data.local.DriveItemEntity(
          id = 3L, name = "b1.jpg", mimeType = "image/jpeg", fileType = "image",
          sizeBytes = f3.length(), localPath = f3.absolutePath, isStarred = false, createdAt = 300L,
        ),
      )

      val existingDup = com.example.data.media.MediaDeduplicator.findExistingDuplicate(f2, listOf(items[0], items[2]))
      org.junit.Assert.assertEquals(1L, existingDup?.id)

      val groups = com.example.data.media.MediaDeduplicator.findDuplicateGroups(items)
      org.junit.Assert.assertEquals(1, groups.size)
      org.junit.Assert.assertEquals(2L, groups[0].recommendedKeepId)
      org.junit.Assert.assertEquals(1, groups[0].extraCopiesCount)
      org.junit.Assert.assertEquals(f1.length(), groups[0].reclaimableBytes)
    } finally {
      dir.deleteRecursively()
    }
  }
}
