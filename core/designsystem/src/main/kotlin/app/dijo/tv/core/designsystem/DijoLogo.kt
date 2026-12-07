package app.dijo.tv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.tv.material3.Text
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The "dj" tile (About and help, Come back): 56 px, a 140-degree violet-to-navy gradient. */
@Composable
fun DijoLogo(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(56.cdp)
            .clip(RoundedCornerShape(16.cdp))
            .background(LogoGradient),
        contentAlignment = Alignment.Center,
    ) {
        Text("dj", style = dijoText(DijoText.LogoMark), color = DijoColors.LogoText)
    }
}

/** CSS linear-gradient(140deg, ...): 140 degrees clockwise from "up", across the whole tile. */
private val LogoGradient = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val angle = Math.toRadians(140.0)
        val dx = sin(angle).toFloat()
        val dy = -cos(angle).toFloat()
        // Half the gradient line's length, as CSS defines it for a box of this size.
        val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        return LinearGradientShader(
            from = Offset(c.x - dx * half, c.y - dy * half),
            to = Offset(c.x + dx * half, c.y + dy * half),
            colors = listOf(DijoColors.LogoStart, DijoColors.LogoEnd),
        )
    }
}
