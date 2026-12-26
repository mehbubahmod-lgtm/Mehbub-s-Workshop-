package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.state.AppDestination

@Composable
fun NavGradientIcon(
    destination: AppDestination,
    contentDescription: String,
    modifier: Modifier = Modifier.size(26.dp),
) {
    Canvas(
        modifier = modifier.semantics {
            this.contentDescription = contentDescription
        }
    ) {
        when (destination) {
            AppDestination.DASHBOARD -> drawDashboardGridIcon()
            AppDestination.NOTES -> drawNotesIcon()
            AppDestination.DRIVE -> drawDriveCloudIcon()
            AppDestination.SCANNER -> drawScannerIcon()
            AppDestination.MEDIA -> drawMediaFolderIcon()
            AppDestination.DOWNLOADER -> drawDownloaderIcon()
            AppDestination.SETTINGS -> drawDownloaderIcon()
        }
    }
}

private fun DrawScope.drawDashboardGridIcon() {
    val w = size.width
    val h = size.height
    val brush = Brush.linearGradient(
        colors = listOf(Color(0xFF4F7CFF), Color(0xFF3341D8)),
        start = Offset(0f, 0f),
        end = Offset(w, h),
    )
    val gap = w * 0.11f
    val padX = w * 0.08f
    val padY = h * 0.08f
    val colW = (w - padX * 2f - gap) / 2f
    val tallH = (h - padY * 2f - gap) * 0.62f
    val shortH = (h - padY * 2f - gap) * 0.38f
    val r = CornerRadius(w * 0.11f, w * 0.11f)

    // Top-left (tall)
    drawRoundRect(brush, Offset(padX, padY), Size(colW, tallH), r)
    // Top-right (short)
    drawRoundRect(brush, Offset(padX + colW + gap, padY), Size(colW, shortH), r)
    // Bottom-left (short)
    drawRoundRect(brush, Offset(padX, padY + tallH + gap), Size(colW, shortH), r)
    // Bottom-right (tall)
    drawRoundRect(brush, Offset(padX + colW + gap, padY + shortH + gap), Size(colW, tallH), r)
}

private fun DrawScope.drawNotesIcon() {
    val w = size.width
    val h = size.height
    val sheetBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF4EE1CC), Color(0xFF0FB5C6), Color(0xFF0D9488)),
        start = Offset(0f, 0f),
        end = Offset(w * 0.78f, h * 0.92f),
    )
    // Main teal rounded sheet
    val sheetW = w * 0.68f
    val sheetH = h * 0.80f
    val sheetLeft = w * 0.08f
    val sheetTop = h * 0.10f
    drawRoundRect(
        brush = sheetBrush,
        topLeft = Offset(sheetLeft, sheetTop),
        size = Size(sheetW, sheetH),
        cornerRadius = CornerRadius(w * 0.13f, w * 0.13f),
    )

    // White horizontal text lines
    val lineColor = Color.White.copy(alpha = 0.94f)
    val lineStroke = w * 0.075f
    drawLine(
        color = lineColor,
        start = Offset(sheetLeft + sheetW * 0.22f, sheetTop + sheetH * 0.28f),
        end = Offset(sheetLeft + sheetW * 0.76f, sheetTop + sheetH * 0.28f),
        strokeWidth = lineStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = lineColor,
        start = Offset(sheetLeft + sheetW * 0.22f, sheetTop + sheetH * 0.50f),
        end = Offset(sheetLeft + sheetW * 0.76f, sheetTop + sheetH * 0.50f),
        strokeWidth = lineStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = lineColor,
        start = Offset(sheetLeft + sheetW * 0.22f, sheetTop + sheetH * 0.72f),
        end = Offset(sheetLeft + sheetW * 0.52f, sheetTop + sheetH * 0.72f),
        strokeWidth = lineStroke,
        cap = StrokeCap.Round,
    )

    // Angled dark slate pencil with subtle white separation
    val pivot = Offset(w * 0.76f, h * 0.68f)
    rotate(degrees = 42f, pivot = pivot) {
        val pw = w * 0.18f
        val ph = h * 0.42f
        val px = pivot.x - pw / 2f
        val py = pivot.y - ph / 2f

        // White halo separator
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(px - w * 0.045f, py - h * 0.045f),
            size = Size(pw + w * 0.09f, ph + h * 0.18f),
            cornerRadius = CornerRadius(pw * 0.6f, pw * 0.6f),
        )
        // Pencil body
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF334155), Color(0xFF0F172A)),
                startY = py,
                endY = py + ph,
            ),
            topLeft = Offset(px, py),
            size = Size(pw, ph * 0.78f),
            cornerRadius = CornerRadius(pw * 0.3f, pw * 0.3f),
        )
        // Pencil tip
        val tipPath = Path().apply {
            moveTo(px, py + ph * 0.78f)
            lineTo(px + pw, py + ph * 0.78f)
            lineTo(px + pw / 2f, py + ph * 1.12f)
            close()
        }
        drawPath(tipPath, color = Color(0xFF1E293B))
    }
}

private fun DrawScope.drawDriveCloudIcon() {
    val w = size.width
    val h = size.height
    val cloudPath = Path().apply {
        moveTo(w * 0.25f, h * 0.78f)
        lineTo(w * 0.76f, h * 0.78f)
        cubicTo(
            w * 0.90f, h * 0.78f,
            w * 0.95f, h * 0.66f,
            w * 0.95f, h * 0.56f,
        )
        cubicTo(
            w * 0.95f, h * 0.44f,
            w * 0.85f, h * 0.36f,
            w * 0.73f, h * 0.37f,
        )
        cubicTo(
            w * 0.70f, h * 0.21f,
            w * 0.55f, h * 0.14f,
            w * 0.42f, h * 0.20f,
        )
        cubicTo(
            w * 0.33f, h * 0.24f,
            w * 0.28f, h * 0.32f,
            w * 0.27f, h * 0.40f,
        )
        cubicTo(
            w * 0.13f, h * 0.41f,
            w * 0.05f, h * 0.50f,
            w * 0.05f, h * 0.60f,
        )
        cubicTo(
            w * 0.05f, h * 0.71f,
            w * 0.14f, h * 0.78f,
            w * 0.25f, h * 0.78f,
        )
        close()
    }
    drawPath(
        path = cloudPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF38BDF8), Color(0xFF2563EB)),
            startY = h * 0.14f,
            endY = h * 0.82f,
        ),
    )
}

private fun DrawScope.drawScannerIcon() {
    val w = size.width
    val h = size.height
    val grad = Brush.linearGradient(
        colors = listOf(Color(0xFF4F6BFF), Color(0xFF9333EA), Color(0xFFD946EF)),
        start = Offset(0f, 0f),
        end = Offset(w, h),
    )
    val strokeW = w * 0.088f
    val cornerLen = w * 0.20f
    val pad = w * 0.10f
    val r = w * 0.08f

    // 4 L-shaped corner brackets
    val brackets = Path().apply {
        // Top-left
        moveTo(pad, pad + cornerLen)
        lineTo(pad, pad + r)
        quadraticTo(pad, pad, pad + r, pad)
        lineTo(pad + cornerLen, pad)
        // Top-right
        moveTo(w - pad - cornerLen, pad)
        lineTo(w - pad - r, pad)
        quadraticTo(w - pad, pad, w - pad, pad + r)
        lineTo(w - pad, pad + cornerLen)
        // Bottom-left
        moveTo(pad, h - pad - cornerLen)
        lineTo(pad, h - pad - r)
        quadraticTo(pad, h - pad, pad + r, h - pad)
        lineTo(pad + cornerLen, h - pad)
        // Bottom-right
        moveTo(w - pad - cornerLen, h - pad)
        lineTo(w - pad - r, h - pad)
        quadraticTo(w - pad, h - pad, w - pad, h - pad - r)
        lineTo(w - pad, h - pad - cornerLen)
    }
    drawPath(
        path = brackets,
        brush = grad,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Inner document upper & lower blocks
    val docW = w * 0.44f
    val docLeft = (w - docW) / 2f
    drawRoundRect(
        brush = grad,
        topLeft = Offset(docLeft, h * 0.24f),
        size = Size(docW, h * 0.19f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    )
    drawRoundRect(
        brush = grad,
        topLeft = Offset(docLeft, h * 0.56f),
        size = Size(docW, h * 0.19f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    )

    // Horizontal scan line
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF7C3AED), Color(0xFFE879F9), Color(0xFF7C3AED)),
        ),
        start = Offset(w * 0.16f, h * 0.495f),
        end = Offset(w * 0.84f, h * 0.495f),
        strokeWidth = w * 0.07f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawMediaFolderIcon() {
    val w = size.width
    val h = size.height

    // Warm coral/orange L-shaped back layer
    val backPath = Path().apply {
        moveTo(w * 0.11f, h * 0.30f)
        lineTo(w * 0.11f, h * 0.72f)
        quadraticTo(w * 0.11f, h * 0.85f, w * 0.24f, h * 0.85f)
        lineTo(w * 0.76f, h * 0.85f)
    }
    drawPath(
        path = backPath,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFB7185), Color(0xFFFB923C), Color(0xFFFCD34D)),
            start = Offset(w * 0.10f, h * 0.28f),
            end = Offset(w * 0.80f, h * 0.88f),
        ),
        style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Dark slate rounded folder-photo card
    val cardLeft = w * 0.21f
    val cardTop = h * 0.16f
    val cardW = w * 0.69f
    val cardH = h * 0.56f
    val cardPath = Path().apply {
        moveTo(cardLeft + cardW * 0.14f, cardTop)
        lineTo(cardLeft + cardW * 0.34f, cardTop)
        lineTo(cardLeft + cardW * 0.44f, cardTop + cardH * 0.16f)
        lineTo(cardLeft + cardW * 0.86f, cardTop + cardH * 0.16f)
        quadraticTo(cardLeft + cardW, cardTop + cardH * 0.16f, cardLeft + cardW, cardTop + cardH * 0.34f)
        lineTo(cardLeft + cardW, cardTop + cardH * 0.82f)
        quadraticTo(cardLeft + cardW, cardTop + cardH, cardLeft + cardW * 0.86f, cardTop + cardH)
        lineTo(cardLeft + cardW * 0.14f, cardTop + cardH)
        quadraticTo(cardLeft, cardTop + cardH, cardLeft, cardTop + cardH * 0.82f)
        lineTo(cardLeft, cardTop + cardH * 0.18f)
        quadraticTo(cardLeft, cardTop, cardLeft + cardW * 0.14f, cardTop)
        close()
    }
    drawPath(
        path = cardPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF334155), Color(0xFF1E293B)),
            startY = cardTop,
            endY = cardTop + cardH,
        ),
    )

    // Sun inside photo card
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFDE047), Color(0xFFFB923C)),
            startY = cardTop + cardH * 0.24f,
            endY = cardTop + cardH * 0.52f,
        ),
        radius = cardW * 0.115f,
        center = Offset(cardLeft + cardW * 0.33f, cardTop + cardH * 0.40f),
    )

    // Warm sunset mountain peaks inside card
    val mtnPath = Path().apply {
        moveTo(cardLeft + cardW * 0.14f, cardTop + cardH * 0.86f)
        lineTo(cardLeft + cardW * 0.35f, cardTop + cardH * 0.62f)
        lineTo(cardLeft + cardW * 0.49f, cardTop + cardH * 0.74f)
        lineTo(cardLeft + cardW * 0.68f, cardTop + cardH * 0.45f)
        lineTo(cardLeft + cardW * 0.87f, cardTop + cardH * 0.86f)
        close()
    }
    drawPath(
        path = mtnPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFB923C), Color(0xFFF43F5E)),
            startY = cardTop + cardH * 0.42f,
            endY = cardTop + cardH * 0.88f,
        ),
    )
}

private fun DrawScope.drawDownloaderIcon() {
    val w = size.width
    val h = size.height
    val grad = Brush.verticalGradient(
        colors = listOf(Color(0xFF2DD4BF), Color(0xFF0EA5E9), Color(0xFF3341D8)),
        startY = h * 0.08f,
        endY = h * 0.90f,
    )
    val strokeW = w * 0.115f

    // Arrow shaft
    drawLine(
        brush = grad,
        start = Offset(w * 0.50f, h * 0.14f),
        end = Offset(w * 0.50f, h * 0.60f),
        strokeWidth = strokeW,
        cap = StrokeCap.Round,
    )
    // Arrow chevron head
    val chevron = Path().apply {
        moveTo(w * 0.28f, h * 0.43f)
        lineTo(w * 0.50f, h * 0.64f)
        lineTo(w * 0.72f, h * 0.43f)
    }
    drawPath(
        path = chevron,
        brush = grad,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Rounded U-tray at bottom
    val tray = Path().apply {
        moveTo(w * 0.17f, h * 0.68f)
        lineTo(w * 0.17f, h * 0.74f)
        quadraticTo(w * 0.17f, h * 0.86f, w * 0.30f, h * 0.86f)
        lineTo(w * 0.70f, h * 0.86f)
        quadraticTo(w * 0.83f, h * 0.86f, w * 0.83f, h * 0.74f)
        lineTo(w * 0.83f, h * 0.68f)
    }
    drawPath(
        path = tray,
        brush = grad,
        style = Stroke(width = strokeW * 0.92f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}
