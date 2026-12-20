package fr.celian.mire.camera

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import fr.celian.mire.guide.Box
import fr.celian.mire.guide.GuideState
import fr.celian.mire.guide.LEVEL_TOLERANCE_DEG
import kotlin.math.abs

val ReadyGreen = Color(0xFF7CE38B)
val Amber = Color(0xFFF2C14E)

/** Thirds grid, target frame, direction line, reticle and level. */
fun DrawScope.drawGuides(box: Box?, state: GuideState?, rollDeg: Float?, draft: Box?) {
    val w = size.width
    val h = size.height
    val thin = 1.dp.toPx()

    val grid = Color.White.copy(alpha = 0.22f)
    for (i in 1..2) {
        drawLine(grid, Offset(w * i / 3f, 0f), Offset(w * i / 3f, h), thin)
        drawLine(grid, Offset(0f, h * i / 3f), Offset(w, h * i / 3f), thin)
    }

    if (box != null) {
        val aligned = state?.aligned == true
        val color = if (aligned) ReadyGreen else Color.White
        val left = (box.cx - box.size / 2f) * w
        val top = (box.cy - box.size / 2f) * h
        val right = left + box.size * w
        val bottom = top + box.size * h
        clipRect(left, top, right, bottom, ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.42f))
        }
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            cornerRadius = CornerRadius(14.dp.toPx()),
            style = Stroke(width = 3.dp.toPx()),
        )
        if (!aligned) {
            val target = Offset((box.cx * w).coerceIn(0f, w), (box.cy * h).coerceIn(0f, h))
            drawLine(color.copy(alpha = 0.85f), center, target, 2.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(color, 7.dp.toPx(), target)
        }
    }

    if (draft != null) {
        drawRoundRect(
            color = Amber,
            topLeft = Offset((draft.cx - draft.size / 2f) * w, (draft.cy - draft.size / 2f) * h),
            size = Size(draft.size * w, draft.size * h),
            cornerRadius = CornerRadius(14.dp.toPx()),
            style = Stroke(width = 2.dp.toPx()),
        )
    }

    drawCircle(Color.White.copy(alpha = 0.9f), 10.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))

    if (rollDeg != null && abs(rollDeg) < 45f) {
        val level = abs(rollDeg) <= LEVEL_TOLERANCE_DEG
        val color = if (level) ReadyGreen else Amber
        val half = w * 0.14f
        val gap = 6.dp.toPx()
        val tick = 14.dp.toPx()
        rotate(rollDeg, center) {
            drawLine(color, Offset(center.x - half, center.y), Offset(center.x + half, center.y), 2.dp.toPx(), cap = StrokeCap.Round)
        }
        drawLine(color.copy(alpha = 0.7f), Offset(center.x - half - gap - tick, center.y), Offset(center.x - half - gap, center.y), 2.dp.toPx())
        drawLine(color.copy(alpha = 0.7f), Offset(center.x + half + gap, center.y), Offset(center.x + half + gap + tick, center.y), 2.dp.toPx())
    }
}
