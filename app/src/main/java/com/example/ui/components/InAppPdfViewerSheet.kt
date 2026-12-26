package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ScanDocumentEntity
import com.example.data.local.SyncStatus
import com.example.data.scan.ScanPdfPipeline
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.appStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun InAppPdfViewerSheet(
    scan: ScanDocumentEntity,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onResolveKeepLocal: () -> Unit,
    onResolveUseCloud: () -> Unit,
) {
    val s = appStrings()
    val lang = LocalAppLanguage.current
    var pageCount by remember(scan.pdfPath, scan.updatedAt) { mutableIntStateOf(scan.pageCount.coerceAtLeast(1)) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val localExists = remember(scan.pdfPath, scan.updatedAt) { File(scan.pdfPath).exists() }

    LaunchedEffect(scan.pdfPath, scan.updatedAt) {
        val detected = withContext(Dispatchers.IO) {
            ScanPdfPipeline.readPdfPageCount(scan.pdfPath)
        }
        if (detected > 0) pageCount = detected
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler { onDismiss() }
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Top Glass Header
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = glassBorder(highlighted = true),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("pdf_viewer_close_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close PDF viewer")
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = scan.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val meta = if (lang == AppLanguage.BN) {
                                    "${pageCount.toBengali()} পৃষ্ঠা • ${formatSizeBengali(scan.pdfSizeBytes)}"
                                } else {
                                    "$pageCount pages • ${formatSizeBengali(scan.pdfSizeBytes)}"
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SyncStatusBadge(syncStatus = scan.syncStatus)
                            }
                        }
                        IconButton(
                            onClick = {
                                zoomScale = when {
                                    zoomScale < 1.3f -> 1.5f
                                    zoomScale < 1.8f -> 2f
                                    else -> 1f
                                }
                            },
                            modifier = Modifier.testTag("pdf_viewer_zoom_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = "Zoom PDF",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                if (scan.syncStatus == SyncStatus.CONFLICT) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = s.syncStatusConflict,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onResolveKeepLocal) {
                                Text(s.scansConflictKeepLocal)
                            }
                            TextButton(onClick = onResolveUseCloud) {
                                Text(s.scansConflictUseCloud)
                            }
                        }
                    }
                }

                // Multi-page PDF Renderer Feed (100% local, no Drive download needed)
                if (!localExists) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        IllustratedEmptyState(
                            title = if (lang == AppLanguage.BN) "PDF ফাইল ডিভাইসে নেই" else "Local PDF not found",
                            subtitle = if (lang == AppLanguage.BN) {
                                "ফাইলটি এখনও ডাউনলোড বা রিস্টোর হয়নি।"
                            } else {
                                "This PDF has not finished syncing or restoring locally."
                            },
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("pdf_viewer_pages_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(count = pageCount, key = { idx -> "${scan.id}_page_$idx" }) { pageIndex ->
                            PdfRenderedPageCard(
                                pdfPath = scan.pdfPath,
                                updatedAt = scan.updatedAt,
                                pageIndex = pageIndex,
                                totalPages = pageCount,
                                zoomScale = zoomScale,
                            )
                        }
                    }
                }

                // Bottom Action Bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = glassBorder(highlighted = true),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onOpenExternal,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pdf_viewer_open_external_btn"),
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.scansOpenExternalBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onDownload,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pdf_viewer_download_btn"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.scansDownloadPdfBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onShare,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pdf_viewer_share_btn"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.scansSharePdfBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfRenderedPageCard(
    pdfPath: String,
    updatedAt: Long,
    pageIndex: Int,
    totalPages: Int,
    zoomScale: Float,
) {
    val lang = LocalAppLanguage.current
    var pageBitmap by remember(pdfPath, updatedAt, pageIndex, zoomScale) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(pdfPath, updatedAt, pageIndex) { mutableStateOf(true) }

    LaunchedEffect(pdfPath, updatedAt, pageIndex, zoomScale) {
        isLoading = true
        val widthPx = (960f * zoomScale).toInt().coerceIn(720, 1500)
        pageBitmap = withContext(Dispatchers.IO) {
            ScanPdfPipeline.renderPdfPageBitmap(pdfPath, pageIndex = pageIndex, targetWidth = widthPx)
        }
        isLoading = false
    }

    GlassCard(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val pageBadge = if (lang == AppLanguage.BN) {
                    "পৃষ্ঠা ${(pageIndex + 1).toBengali()} / ${totalPages.toBengali()}"
                } else {
                    "Page ${pageIndex + 1} / $totalPages"
                }
                Text(
                    text = pageBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (zoomScale > 1.05f) {
                    Text(
                        text = "${zoomScale}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            val bmp = pageBitmap
            if (bmp != null) {
                val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (zoomScale > 1.05f) Modifier.horizontalScroll(rememberScrollState()) else Modifier,
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White),
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = if (zoomScale > 1.05f) {
                            Modifier
                                .width((360 * zoomScale).dp)
                                .aspectRatio(aspect)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspect)
                        },
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
            }
        }
    }
}
