package app.dijo.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.tv.material3.Text
import app.dijo.tv.core.designsystem.DijoColors
import app.dijo.tv.core.designsystem.DijoMetrics
import app.dijo.tv.core.designsystem.DijoText
import app.dijo.tv.core.designsystem.DijoTheme
import app.dijo.tv.core.designsystem.cdp
import app.dijo.tv.core.designsystem.dijoText

/** Single Activity. M1 shows a placeholder drawn with the design tokens; the home screen arrives in M2. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DijoTheme {
                Box(Modifier.fillMaxSize().background(DijoColors.Background)) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = DijoMetrics.SCREEN_PADDING_H.cdp, top = 32.cdp),
                    ) {
                        Text("dijo-tv", style = dijoText(DijoText.Clock), color = DijoColors.TextPrimary)
                        Text(
                            "Foundation build ${BuildConfig.VERSION_NAME}",
                            style = dijoText(DijoText.Date),
                            color = DijoColors.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
