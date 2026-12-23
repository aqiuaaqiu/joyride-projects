package inc.`fun`.joyride

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.*
import inc.`fun`.joyride.art.HomeView
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36], qualifiers="zh-rCN")
class TimerUiTest {
    private fun View.tree(): Sequence<View> = sequence {
        yield(this@tree)
        if (this@tree is ViewGroup)
            for (n in 0 until childCount) yieldAll(getChildAt(n).tree())
    }
    private fun Activity.clean() {
        getSharedPreferences("session_timer", Context.MODE_PRIVATE).edit().clear().commit()
    }
    @Test fun customDurationAndPresets() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val context = controller.get()
        context.setTheme(R.style.App)
        context.clean()
        var changes = 0
        val dialog = TimerSettings.show(context) { changes++ }
        val all = dialog.window!!.decorView.tree()
        val field = all.filterIsInstance<EditText>().single()
        val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        assertEquals("保存", save.text.toString())
        assertEquals("15", field.text.toString())
        for (n in listOf("10","15","30","60")) {
            val button = all.filterIsInstance<Button>().single { it.text.toString() == n }
            assertTrue(button.performClick())
            assertTrue(button.isSelected)
            assertEquals(n, field.text.toString())
            assertTrue(save.isEnabled)
        }
        for (s in listOf("", "0", "1441", "99999999999999")) {
            field.setText(s)
            assertFalse(save.isEnabled)
        }
        field.setText("37")
        assertTrue(save.isEnabled)
        save.performClick()
        assertEquals(1, changes)
        assertEquals(37, TimerSettings.read(context))
        val dialog2 = TimerSettings.show(context) { changes++ }
        val second = dialog2.window!!.decorView.tree().filterIsInstance<EditText>().single()
        assertEquals("37", second.text.toString())
        second.setText("92")
        dialog2.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        assertEquals(1, changes)
        assertEquals(37, TimerSettings.read(context))
        controller.pause().stop().destroy()
    }
    @Test fun homeUpdatesOnSaveAndRetainsLimit() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        app.getSharedPreferences("session_timer", 0).edit().clear().commit()
        app.getSharedPreferences("setup", 0).edit().putBoolean("welcomed", true).putBoolean("finished",true).commit()
        app.getSharedPreferences("account", 0).edit().putString("session","test-only").commit()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val screen = controller.get().window.decorView.tree().filterIsInstance<HomeView>().single()
        val timer = screen.tree().filterIsInstance<Chronometer>().single()
        assertEquals("时长 · 15 分钟", timer.text.toString())
        assertTrue(timer.performClick())
        val dlg = ShadowAlertDialog.getLatestAlertDialog()
        dlg.window!!.decorView.tree().filterIsInstance<EditText>().single().setText("23")
        assertTrue(dlg.getButton(AlertDialog.BUTTON_POSITIVE).performClick())
        assertEquals("时长 · 23 分钟", timer.text.toString())
        screen.show(live=false, pending=true, message="")
        assertFalse(timer.isClickable)
        assertEquals(View.INVISIBLE, timer.visibility)
        screen.show(live=false, pending=false, message="")
        assertTrue(timer.isClickable)
        controller.recreate()
        val clock = controller.get().window.decorView.tree().filterIsInstance<Chronometer>().single()
        assertEquals("时长 · 23 分钟", clock.text.toString())
        assertEquals(1_380_000L, SessionDuration.millis(TimerSettings.read(controller.get())))
        controller.pause().stop().destroy()
    }
}
