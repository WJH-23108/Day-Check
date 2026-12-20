package com.daycheck.app.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap

/**
 * 组件的图形全部自己画成位图。
 *
 * 为什么不用 Glance 的 Box + cornerRadius 拼圆圈：Glance 没有「描边」修饰符，
 * 「空心圆 + 勾」这种图形拼不出来。画成 Bitmap 交给 ImageView 显示，
 * 形状、线宽、圆角都能精确控制，也不会因为桌面把 RemoteViews 的
 * padding / margin 吃掉而变形。
 */
object WidgetArt {

    /** 未打卡：一圈描边。 */
    fun ring(sizePx: Int, color: Int, strokeFraction: Float = 0.075f): Bitmap {
        val bmp = createBitmap(sizePx, sizePx)
        val c = Canvas(bmp)
        val stroke = sizePx * strokeFraction
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        val r = (sizePx - stroke) / 2f
        c.drawCircle(sizePx / 2f, sizePx / 2f, r, paint)
        return bmp
    }

    /** 已打卡：实心圆 + 白色勾。 */
    fun checked(sizePx: Int, fillColor: Int, checkColor: Int = Color.WHITE): Bitmap {
        val bmp = createBitmap(sizePx, sizePx)
        val c = Canvas(bmp)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, fill)

        // 勾的三个点按比例取，换任何尺寸都不会走形
        val path = Path().apply {
            moveTo(sizePx * 0.28f, sizePx * 0.52f)
            lineTo(sizePx * 0.44f, sizePx * 0.68f)
            lineTo(sizePx * 0.73f, sizePx * 0.35f)
        }
        val check = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = checkColor
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.105f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        c.drawPath(path, check)
        return bmp
    }

    fun isNight(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
}
