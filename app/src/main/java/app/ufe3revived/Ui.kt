package app.ufe3revived

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

object Warna {
    val navy = 0xFF070D1F.toInt()
    val panel = 0xFF0E1830.toInt()
    val panel2 = 0xFF16233F.toInt()
    val garis = 0xFF22335A.toInt()
    val aksen = 0xFF38BDF8.toInt()
    val teks = 0xFFE6EDF7.toInt()
    val redup = 0xFF8A99B5.toInt()
    val bahaya = 0xFFF87171.toInt()
    val ok = 0xFF4ADE80.toInt()
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

object Ui {
    fun round(ctx: Context, color: Int, radiusDp: Int, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = ctx.dp(radiusDp).toFloat()
            if (stroke != null) setStroke(ctx.dp(1), stroke)
        }

    fun text(ctx: Context, s: CharSequence, sp: Float, color: Int, bold: Boolean = false): TextView =
        TextView(ctx).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setLineSpacing(0f, 1.12f)
        }

    fun button(ctx: Context, label: String, primary: Boolean = false, onClick: () -> Unit): TextView {
        val bg = round(ctx, if (primary) Warna.aksen else Warna.panel2, 14, if (primary) null else Warna.garis)
        return TextView(ctx).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (primary) Warna.navy else Warna.teks)
            setPadding(ctx.dp(18), ctx.dp(14), ctx.dp(18), ctx.dp(14))
            background = RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), bg, null)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    fun chip(ctx: Context, label: String, selected: Boolean = false): TextView {
        val bg = round(ctx, if (selected) Warna.aksen else Warna.panel2, 20, if (selected) null else Warna.garis)
        return TextView(ctx).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (selected) Warna.navy else Warna.teks)
            setPadding(ctx.dp(14), ctx.dp(9), ctx.dp(14), ctx.dp(9))
            background = RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), bg, null)
            isClickable = true
            isFocusable = true
        }
    }

    fun card(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = round(ctx, Warna.panel, 16, Warna.garis)
        setPadding(ctx.dp(16), ctx.dp(16), ctx.dp(16), ctx.dp(16))
    }

    fun fmtBytes(b: Long): String {
        val loc = Locale("id", "ID")
        val gb = b / 1073741824.0
        return if (gb >= 1.0) String.format(loc, "%.2f GB", gb) else String.format(loc, "%.0f MB", b / 1048576.0)
    }
}
