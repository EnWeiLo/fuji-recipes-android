package com.enweilo.fujirecipes

import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.enweilo.fujirecipes.data.RecipeText
import com.enweilo.fujirecipes.polaroid.RecipePrint
import com.enweilo.fujirecipes.polaroid.Ratio
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Screenshots of the magazine look: list, detail, paste import, polaroid with the recipe printed, the other tabs, dark mode. */
@RunWith(AndroidJUnit4::class)
class MagazineShotTest {

    private val sample = """
        【富士食堂食譜】
        名稱：DAY ETERNA
        底片模擬：Eterna
        動態範圍：DR200
        高光：-1
        暗部：+2
        色彩：+1
        銳利度：-1
        清晰度：0
        降噪：-4
        顆粒：弱/小
        色彩效果：強
        色彩效果藍：弱
        白平衡：5300K
        白平衡偏移：R+1 B-1
        曝光補償：-2/3
        說明：白天電影感，陽光暖、陰影冷，曝光以亮部為準
        【結束】

        【富士食堂食譜】
        名稱：NIGHT ETERNA
        底片模擬：Eterna
        動態範圍：DR400
        高光：-2
        暗部：+1
        色彩：+2
        顆粒：弱/小
        色彩效果：強
        色彩效果藍：強
        白平衡：4000K
        白平衡偏移：R0 B+1
        ISO：自動 上限6400
        曝光補償：-2/3
        說明：夜晚電影感，暖色燈光配藍色陰影
        【結束】
    """.trimIndent()

    @Test
    fun parser() {
        val list = RecipeText.parse(sample)
        assertEquals(2, list.size)
        val a = list[0]
        assertEquals("DAY ETERNA", a.name)
        assertEquals("ETERNA / Cinema", a.filmSim)
        assertEquals("DR200", a.dr)
        assertEquals("-1", a.highlight)
        assertEquals("+2", a.shadow)
        assertEquals("弱／小", a.grain)
        assertEquals("強", a.colorChrome)
        assertEquals("色溫", a.wb)
        assertEquals("5300", a.kelvin)
        assertEquals("+1", a.shiftR)
        assertEquals("-1", a.shiftB)
        assertEquals("Auto 至 6400", list[1].iso)
        // and back again
        val again = RecipeText.parse(RecipeText.format(a)).single()
        assertEquals(a.copy(id = "", createdAt = 0, updatedAt = 0), again.copy(id = "", createdAt = 0, updatedAt = 0))
    }

    @Test
    fun screens() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val c = (ctx.applicationContext as FujiApp).controller

        val file = File(ctx.cacheDir, "sample_exif.jpg")
        inst.context.assets.open("sample_exif.jpg").use { input -> file.outputStream().use { input.copyTo(it) } }
        val uri = Uri.fromFile(file)

        ActivityScenario.launch(MainActivity::class.java).use {
            Thread.sleep(1500)
            inst.runOnMainSync {
                c.setTheme(1)
                RecipeText.parse(sample).forEach { c.saveRecipeForTest(it) }
                c.tab = Tab.Recipes
            }
            Thread.sleep(1500)
            shot(inst, "m_01_list")

            inst.runOnMainSync { c.openDetail(c.recipes.first().id) }
            Thread.sleep(1500)
            shot(inst, "m_02_detail")
            inst.runOnMainSync { c.back() }
            Thread.sleep(800)

            inst.runOnMainSync { c.importSharedText(sample.replace("DAY ETERNA", "Golden Hour").replace("NIGHT ETERNA", "Neon Rain")) }
            Thread.sleep(1200)
            shot(inst, "m_03_import")
            inst.runOnMainSync { c.dismissImport() }
            Thread.sleep(600)

            inst.runOnMainSync { c.tab = Tab.Polaroid }
            Thread.sleep(800)
            inst.runOnMainSync { c.polaroid.addPhotos(listOf(uri), true) }
            Thread.sleep(4000)
            val day = c.recipes.first { it.name == "DAY ETERNA" }
            inst.runOnMainSync {
                c.polaroid.useSavedRecipe(day)
                c.polaroid.setRecipePrint(RecipePrint.Standard)
                c.polaroid.setRatio(Ratio.Mini)
            }
            Thread.sleep(1500)
            shot(inst, "m_04_polaroid_standard")
            inst.runOnMainSync {
                c.polaroid.setRatio(Ratio.Wide)
                c.polaroid.setRecipePrint(RecipePrint.Full)
            }
            Thread.sleep(1500)
            shot(inst, "m_05_polaroid_full")
            val dev = androidx.test.uiautomator.UiDevice.getInstance(inst)
            val tool = dev.findObjects(androidx.test.uiautomator.By.text("食譜")).minByOrNull { it.visibleBounds.top }
            tool?.click()
            Thread.sleep(1200)
            shot(inst, "m_05b_polaroid_recipe_tool")
            dev.swipe(540, 2000, 540, 1300, 20)
            Thread.sleep(800)
            shot(inst, "m_05c_polaroid_recipe_tool_scrolled")

            inst.runOnMainSync { c.tab = Tab.Camera }
            Thread.sleep(1200)
            shot(inst, "m_06_camera")
            inst.runOnMainSync { c.tab = Tab.Bake }
            Thread.sleep(1200)
            shot(inst, "m_07_bake")
            inst.runOnMainSync { c.tab = Tab.Settings }
            Thread.sleep(1200)
            shot(inst, "m_08_settings")

            inst.runOnMainSync {
                c.setTheme(2)
                c.tab = Tab.Recipes
            }
            Thread.sleep(1500)
            shot(inst, "m_09_dark_list")
            inst.runOnMainSync { c.openDetail(c.recipes.first { it.name == "NIGHT ETERNA" }.id) }
            Thread.sleep(1500)
            shot(inst, "m_10_dark_detail")
            inst.runOnMainSync { c.setTheme(0) }
        }
    }

    private fun shot(inst: android.app.Instrumentation, name: String) {
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/rendercheck")
        }
        val resolver = inst.targetContext.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
    }
}
