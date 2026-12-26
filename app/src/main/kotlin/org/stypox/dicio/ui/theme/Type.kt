package org.stypox.dicio.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.stypox.dicio.R

/**
 * Caprasimo is an openly licensed stand-in for Cooper Black, which can't be redistributed.
 * To use another font, replace res/font/holly_title.ttf.
 */
val HollyTitleFont = FontFamily(Font(R.font.holly_title))

// the font only comes in one weight
private fun TextStyle.title() = copy(fontFamily = HollyTitleFont, fontWeight = FontWeight.Normal)

/** Headers and titles use [HollyTitleFont], while regular text uses the system font. */
val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.title(),
        displayMedium = displayMedium.title(),
        displaySmall = displaySmall.title(),
        headlineLarge = headlineLarge.title(),
        headlineMedium = headlineMedium.title(),
        headlineSmall = headlineSmall.title(),
        titleLarge = titleLarge.title(),
    )
}
