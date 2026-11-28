package com.pureqr.app.model

import android.graphics.Color
import androidx.core.graphics.toColorInt

enum class QrColor(val label: String, val color: Int) {
    BLACK("Black", Color.BLACK),
    WHITE("White", Color.WHITE),
    BRAND_BLUE("Pure Blue", "#005FAF".toColorInt()),
    DARK_BLUE("Navy", "#1A237E".toColorInt()),
    DARK_GREEN("Forest", "#1B5E20".toColorInt()),
    DARK_RED("Maroon", "#B71C1C".toColorInt()),
    CHARCOAL("Charcoal", "#212121".toColorInt()),
    PURE_ORANGE("Orange", "#E65100".toColorInt()),
    SOFT_BLUE("Sky Blue", "#D6E3FF".toColorInt()),
    SOFT_GREEN("Mint", "#E8F5E9".toColorInt()),
    SOFT_GREY("Cloud", "#F5F5F5".toColorInt()),
    SOFT_BEIGE("Beige", "#FFF8E1".toColorInt())
}
