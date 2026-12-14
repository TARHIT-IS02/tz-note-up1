package com.tzerone.tznotes.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object TzTypography {
    val FontFamilyUi = FontFamily.SansSerif

    val SectionHeader = TextStyle(
        fontFamily = FontFamilyUi,
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp,
        letterSpacing = 0.9.sp
    )

    val CardTitle = TextStyle(
        fontFamily = FontFamilyUi,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 19.5.sp,
        letterSpacing = (-0.08).sp
    )

    val CardBody = TextStyle(
        fontFamily = FontFamilyUi,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.9.sp
    )

    val EditorTitle = TextStyle(
        fontFamily = FontFamilyUi,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    )

    val EditorBody = TextStyle(
        fontFamily = FontFamilyUi,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 27.2.sp
    )

    val CodeZoneBody = TextStyle(
        fontFamily = FontFamilyUi,
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 25.5.sp
    )

    val ModalTitle = TextStyle(
        fontFamily = FontFamilyUi,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 19.sp,
        lineHeight = 23.75.sp
    )

    val LabelBadge = TextStyle(
        fontFamily = FontFamilyUi,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 11.5.sp,
        letterSpacing = 0.2.sp
    )
}
