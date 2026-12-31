/*
 * Fugueti Launcher, an Android launcher based on Lawnchair.
 * Copyright (C) 2026 Fugueti Launcher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package app.fugueti.metro.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object MetroTokens {
    val paper = Color(0xFFEAF2F7)
    val paperStrong = Color(0xFFF7FAFC)
    val ink = Color(0xFF17365D)
    val inkMuted = Color(0xFF61758C)
    val blue = Color(0xFF4380FF)
    val orange = Color(0xFFFF7A45)
    val green = Color(0xFF5DD59A)

    val darkPaper = Color(0xFF101923)
    val darkPaperStrong = Color(0xFF1A2633)
    val darkInk = Color(0xFFEAF2F7)
    val darkInkMuted = Color(0xFF9FB0C0)

    val tileShape = RoundedCornerShape(24.dp)
    val dockShape = RoundedCornerShape(36.dp)
    val searchShape = RoundedCornerShape(28.dp)

    val tileBorder = 1.dp
    val tilePadding = 16.dp
    val tileGap = 12.dp
}
