package com.area.mobile.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.area.mobile.R

val MichromaFontFamily = FontFamily(
    Font(R.font.michroma_regular, weight = FontWeight.Normal)
)

val BodyFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_kr_regular, weight = FontWeight.Normal),
    Font(R.font.ibm_plex_sans_kr_medium, weight = FontWeight.Medium)
)

val AreaTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = MichromaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = (28 * 1.15).sp
    ),
    titleLarge = TextStyle(
        fontFamily = MichromaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = (18 * 1.15).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = (18 * 1.5).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = (16 * 1.5).sp
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = (14 * 1.5).sp
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = (13 * 1.5).sp
    )
)
