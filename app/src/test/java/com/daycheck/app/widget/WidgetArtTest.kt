package com.daycheck.app.widget

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 组件里的圆圈是纯 Canvas 画出来的，没有真机也能验：
 * 画完检查像素 —— 描边圆必须是空心的，实心圆中间必须是主色，勾必须是白的。
 *
 * 同时把两张位图写到 build/widget-preview/ 下，可以直接打开看效果。
 */
@RunWith(RobolectricTestRunner::class)
// 默认的 legacy 图形模式下 Canvas 是空壳，drawCircle 不产生像素；
// 必须用 NATIVE 才是真的 Skia 在画，测出来的位图才有意义。
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetArtTest {

    private val accent = 0xFF4772FA.toInt()

    @Test
    fun `未打卡是空心圆`() {
        val size = 100
        val bmp = WidgetArt.ring(size, accent)

        assertEquals(size, bmp.width)
        assertEquals(size, bmp.height)

        // 圆心是空的
        assertEquals(0, alphaAt(bmp, size / 2, size / 2))

        // 圆周上是主色
        val onRing = colorAt(bmp, size / 2, (size * 0.04f).toInt())
        assertEquals(accent, onRing)
        assertTrue(alphaAt(bmp, size / 2, size / 2) == 0)

        save(bmp, "ring")
    }

    @Test
    fun `已打卡是实心圆加白勾`() {
        val size = 100
        val bmp = WidgetArt.checked(size, accent)

        // 圆心偏下（避开勾）应该是主色实心
        assertEquals(accent, colorAt(bmp, size / 2, (size * 0.85f).toInt()))

        // 勾的落笔点附近应该是白色
        val checkX = (size * 0.44f).toInt()
        val checkY = (size * 0.68f).toInt()
        val near = findWhite(bmp, checkX, checkY, radius = 4)
        assertTrue("勾应该是白色的", near)

        save(bmp, "checked")
    }

    @Test
    fun `大尺寸也不会越界`() {
        val bmp = WidgetArt.checked(256, accent)
        // 四角必须是透明（圆是内切的）
        assertEquals(0, alphaAt(bmp, 0, 0))
        assertEquals(0, alphaAt(bmp, 255, 255))
    }

    private fun alphaAt(bmp: Bitmap, x: Int, y: Int): Int =
        (bmp.getPixel(x, y) ushr 24) and 0xFF

    private fun colorAt(bmp: Bitmap, x: Int, y: Int): Int =
        bmp.getPixel(x, y) or 0xFF000000.toInt()

    private fun findWhite(bmp: Bitmap, cx: Int, cy: Int, radius: Int): Boolean {
        for (dx in -radius..radius) {
            for (dy in -radius..radius) {
                val x = cx + dx
                val y = cy + dy
                if (x !in 0 until bmp.width || y !in 0 until bmp.height) continue
                val p = bmp.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                if (r > 240 && g > 240 && b > 240) return true
            }
        }
        return false
    }

    /** 写到 build/widget-preview/，方便直接打开确认效果。 */
    private fun save(bmp: Bitmap, name: String) {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = File(context.cacheDir, "widget-preview").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        // Robolectric 的 cacheDir 在 build 里，顺便抄一份到工作区便于查看
        val out = File("build/widget-preview").apply { mkdirs() }
        File(out, "$name.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
