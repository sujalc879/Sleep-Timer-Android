package com.sujal.sleeptimer.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/** Platform colors on Android 12+, with generated Tonal Spot fallback colors on older devices. */
@Composable
fun SleepTimerTheme(
    dynamicColor: Boolean = true,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = sleepTimerColors(context, dynamicColor, darkTheme)

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = remember { MotionScheme.expressive() },
        typography = remember { sleepTimerTypography() },
        content = { ProvideSleepTimerSymbols(content) },
    )
}

/** The Material type scale in the system font, set without extra letter spacing as in the design (D100). */
private fun sleepTimerTypography(): Typography = Typography().run {
    fun TextStyle.tight() = copy(letterSpacing = 0.sp)
    copy(
        titleMedium = titleMedium.tight(),
        titleSmall = titleSmall.tight(),
        bodyLarge = bodyLarge.tight(),
        bodyMedium = bodyMedium.tight(),
        bodySmall = bodySmall.tight(),
        labelLarge = labelLarge.tight(),
        labelMedium = labelMedium.tight(),
        labelSmall = labelSmall.tight(),
    )
}
