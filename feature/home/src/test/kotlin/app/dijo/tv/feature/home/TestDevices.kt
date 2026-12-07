package app.dijo.tv.feature.home

import app.cash.paparazzi.DeviceConfig
import com.android.resources.Density
import com.android.resources.ScreenOrientation

/** Kojo's TV for screenshots: 1920 x 1080 px, so one canvas px is 1.5 screen px, as on the TV. */
internal val TV_1080P = DeviceConfig.PIXEL_5.copy(
    screenWidth = 1920,
    screenHeight = 1080,
    xdpi = 320,
    ydpi = 320,
    density = Density.XHIGH,
    orientation = ScreenOrientation.LANDSCAPE,
    softButtons = false,
)
