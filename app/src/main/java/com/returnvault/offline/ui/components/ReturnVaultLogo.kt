package com.returnvault.offline.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.returnvault.offline.ui.theme.ReturnVaultTheme

/**
 * Reusable geometric ReturnVault logo composable matching the adaptive launcher icon:
 * Rounded Material shield/vault enclosing a receipt corner and crisp return arrow.
 */
@Composable
fun ReturnVaultLogo(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shieldColor: Color = MaterialTheme.colorScheme.primary,
    receiptColor: Color = Color.White,
    arrowColor: Color = Color(0xFF56DBC4)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Shield path
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.88f, h * 0.22f)
            lineTo(w * 0.88f, h * 0.54f)
            cubicTo(w * 0.88f, h * 0.78f, w * 0.70f, h * 0.90f, w * 0.50f, h * 0.96f)
            cubicTo(w * 0.30f, h * 0.90f, w * 0.12f, h * 0.78f, w * 0.12f, h * 0.54f)
            lineTo(w * 0.12f, h * 0.22f)
            close()
        }
        drawPath(path = shield, color = shieldColor)

        // Inner receipt silhouette
        val receipt = Path().apply {
            moveTo(w * 0.32f, h * 0.30f)
            lineTo(w * 0.59f, h * 0.30f)
            lineTo(w * 0.68f, h * 0.39f)
            lineTo(w * 0.68f, h * 0.73f)
            lineTo(w * 0.61f, h * 0.68f)
            lineTo(w * 0.54f, h * 0.73f)
            lineTo(w * 0.46f, h * 0.68f)
            lineTo(w * 0.39f, h * 0.73f)
            lineTo(w * 0.32f, h * 0.68f)
            close()
        }
        drawPath(path = receipt, color = receiptColor)

        // Subtle receipt lines
        val lineStroke = Stroke(width = w * 0.042f, cap = StrokeCap.Round)
        drawLine(shieldColor, Offset(w * 0.39f, h * 0.44f), Offset(w * 0.55f, h * 0.44f), strokeWidth = lineStroke.width, cap = StrokeCap.Round)
        drawLine(shieldColor, Offset(w * 0.39f, h * 0.53f), Offset(w * 0.60f, h * 0.53f), strokeWidth = lineStroke.width, cap = StrokeCap.Round)

        // Curved return arrow
        val arrow = Path().apply {
            moveTo(w * 0.72f, h * 0.43f)
            cubicTo(w * 0.80f, h * 0.54f, w * 0.76f, h * 0.70f, w * 0.63f, h * 0.77f)
            cubicTo(w * 0.53f, h * 0.82f, w * 0.43f, h * 0.82f, w * 0.36f, h * 0.78f)
        }
        drawPath(
            path = arrow,
            color = arrowColor,
            style = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val head = Path().apply {
            moveTo(w * 0.40f, h * 0.69f)
            lineTo(w * 0.33f, h * 0.78f)
            lineTo(w * 0.44f, h * 0.82f)
        }
        drawPath(
            path = head,
            color = arrowColor,
            style = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ReturnVaultLogoPreview() {
    ReturnVaultTheme {
        ReturnVaultLogo(size = 84.dp)
    }
}
