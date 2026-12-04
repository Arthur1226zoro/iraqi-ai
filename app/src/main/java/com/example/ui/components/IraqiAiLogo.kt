package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.IraqiGold
import com.example.ui.theme.IraqiGreen
import com.example.ui.theme.IraqiRed

/**
 * Custom vector/Canvas emblem uniting the Iraqi flag colors (Red, White, Black, Green "الله أكبر")
 * with precision AI neural circuit traces and a glowing AI spark.
 */
@Composable
fun IraqiAiLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val radius = minOf(w, h) * 0.46f

            // Hexagonal AI shield path
            val hexPath = Path().apply {
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60.0 * i) - 90.0)
                    val px = cx + (radius * kotlin.math.cos(angle)).toFloat()
                    val py = cy + (radius * kotlin.math.sin(angle)).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }

            // Clip Iraqi Flag bands inside the geometric hexagon
            clipPath(hexPath) {
                val bandH = (radius * 2f) / 3f
                val topY = cy - radius
                // Top Red band
                drawRect(
                    color = IraqiRed,
                    topLeft = Offset(0f, topY),
                    size = Size(w, bandH)
                )
                // Center White band
                drawRect(
                    color = Color(0xFFFAFAFA),
                    topLeft = Offset(0f, topY + bandH),
                    size = Size(w, bandH)
                )
                // Bottom Obsidian Black band
                drawRect(
                    color = Color(0xFF111827),
                    topLeft = Offset(0f, topY + bandH * 2f),
                    size = Size(w, bandH + 2f)
                )

                // Subtle AI microcircuit lines across top & bottom bands
                val circuitStroke = Stroke(width = w * 0.025f, cap = StrokeCap.Round)
                drawLine(
                    color = Color.White.copy(alpha = 0.35f),
                    start = Offset(w * 0.2f, topY + bandH * 0.45f),
                    end = Offset(w * 0.45f, topY + bandH * 0.45f),
                    strokeWidth = circuitStroke.width
                )
                drawCircle(
                    color = IraqiGold,
                    radius = w * 0.032f,
                    center = Offset(w * 0.46f, topY + bandH * 0.45f)
                )

                drawLine(
                    color = IraqiGreen.copy(alpha = 0.85f),
                    start = Offset(w * 0.55f, topY + bandH * 2.55f),
                    end = Offset(w * 0.8f, topY + bandH * 2.55f),
                    strokeWidth = circuitStroke.width
                )
                drawCircle(
                    color = Color(0xFF34D399),
                    radius = w * 0.032f,
                    center = Offset(w * 0.54f, topY + bandH * 2.55f)
                )
            }

            // Metallic Emerald-Gold border around the hexagon
            drawPath(
                path = hexPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF34D399), IraqiGold, IraqiRed)
                ),
                style = Stroke(width = w * 0.045f)
            )

            // Small AI 4-point spark at top-right vertex
            val sparkCx = cx + radius * 0.68f
            val sparkCy = cy - radius * 0.68f
            val sparkR = w * 0.14f
            val sparkPath = Path().apply {
                moveTo(sparkCx, sparkCy - sparkR)
                quadraticTo(sparkCx, sparkCy, sparkCx + sparkR, sparkCy)
                quadraticTo(sparkCx, sparkCy, sparkCx, sparkCy + sparkR)
                quadraticTo(sparkCx, sparkCy, sparkCx - sparkR, sparkCy)
                quadraticTo(sparkCx, sparkCy, sparkCx, sparkCy - sparkR)
                close()
            }
            drawPath(path = sparkPath, color = IraqiGold)

            // Center Kufic pill backing in subtle translucent white for crispness
            drawRoundRect(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(cx - w * 0.31f, cy - h * 0.11f),
                size = Size(w * 0.62f, h * 0.22f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
            )
        }

        // Kufic green "الله أكبر" calligraphy badge centered inside the white band
        Text(
            text = "الله أكبر",
            color = IraqiGreen,
            fontFamily = CairoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.19f).sp,
            maxLines = 1
        )
    }
}
