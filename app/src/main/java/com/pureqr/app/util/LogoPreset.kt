package com.pureqr.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import com.pureqr.app.R
import com.pureqr.app.model.QrType

/**
 * Ready-made center logos: a colored disc with a white Material icon. They are drawn at runtime,
 * so no image files are needed and nothing is downloaded.
 */
enum class LogoPreset(val label: String, val color: Int, @DrawableRes val icon: Int) {
    LINK("Link", Color.parseColor("#7C3AED"), R.drawable.logo_link),
    LOCATION("Location", Color.parseColor("#E53935"), R.drawable.logo_location),
    EMAIL("Email", Color.parseColor("#F9A825"), R.drawable.logo_email),
    PHONE("Phone", Color.parseColor("#43A047"), R.drawable.logo_phone),
    CHAT("Chat", Color.parseColor("#00897B"), R.drawable.logo_chat),
    WIFI("Wi-Fi", Color.parseColor("#1E88E5"), R.drawable.logo_wifi),
    CONTACT("Contact", Color.parseColor("#0D47A1"), R.drawable.logo_contact),
    PAYMENT("Payment", Color.parseColor("#3949AB"), R.drawable.logo_payment),
    BITCOIN("Bitcoin", Color.parseColor("#F7931A"), R.drawable.logo_bitcoin),
    BOLT("Electric", Color.parseColor("#FBC02D"), R.drawable.logo_bolt),
    POWER("Power", Color.parseColor("#D32F2F"), R.drawable.logo_power),
    BATTERY("Battery", Color.parseColor("#2E7D32"), R.drawable.logo_battery),
    BULB("Light", Color.parseColor("#FF8F00"), R.drawable.logo_bulb),
    CHIP("Chip", Color.parseColor("#455A64"), R.drawable.logo_chip),
    CIRCUIT("Circuit board", Color.parseColor("#00695C"), R.drawable.logo_circuit),
    WRENCH("Tools", Color.parseColor("#616161"), R.drawable.logo_wrench),
    HOME("Home", Color.parseColor("#6D4C41"), R.drawable.logo_home),
    CART("Shop", Color.parseColor("#D81B60"), R.drawable.logo_cart),
    STAR("Star", Color.parseColor("#F57C00"), R.drawable.logo_star),
    HEART("Heart", Color.parseColor("#C2185B"), R.drawable.logo_heart);

    /**
     * Draws the logo. [colorOverride] replaces the disc color; the icon turns dark on light discs so
     * it stays readable.
     */
    fun render(context: Context, sizePx: Int = 256, colorOverride: Int? = null): Bitmap {
        val disc = colorOverride ?: color
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = disc }
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
        ContextCompat.getDrawable(context, icon)?.mutate()?.let { glyph ->
            val inset = (sizePx * 0.22f).toInt()
            glyph.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            glyph.setTint(if (ColorUtils.calculateLuminance(disc) > 0.6) Color.parseColor("#212121") else Color.WHITE)
            glyph.draw(canvas)
        }
        return bitmap
    }

    companion object {
        /** The logo a code gets automatically, as the drawn overlays used to. */
        fun defaultFor(type: QrType): LogoPreset? = when (type) {
            QrType.WIFI -> WIFI
            QrType.CONTACT -> CONTACT
            QrType.CRYPTO -> BITCOIN
            else -> null
        }
    }
}
