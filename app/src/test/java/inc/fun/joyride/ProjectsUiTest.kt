package inc.`fun`.joyride

import android.app.Activity
import android.app.AlertDialog
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import android.content.Intent
import android.net.Uri
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36], qualifiers="zh-rCN")
class ProjectsUiTest {
    private fun View.tree(): Sequence<View> = sequence {
        yield(this@tree)
        if (this@tree is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).tree())
    }
    private fun Activity.nodes()=window.decorView.tree()
    private fun Activity.press(label: String) {
        val v=nodes().filterIsInstance<TextView>().first { it.text.toString() == label }
        assertTrue(v.performClick())
    }
    @Test fun buildProjectToggleSkillAndReload() {
        val app = RuntimeEnvironment.getApplication()
        Projects.save(app,ProjectBook(emptyList()))
        val controller = Robolectric.buildActivity(ProjectActivity::class.java).setup()
        val host = controller.get()
        host.press("＋ 新建项目")
        var inputs = host.nodes().filterIsInstance<EditText>().toList()
        inputs[0].setText("测试项目")
        inputs[1].setText("禁止付费")
        host.press("保存")
        host.press("＋ 新建技能")
        inputs = host.nodes().filterIsInstance<EditText>().toList()
        inputs[0].setText("每日")
        inputs[1].setText("领取免费物品")
        host.press("保存")
        assertEquals(0, Projects.read(host).projects.single().selected.size)
        assertNull(Projects.read(host).current)
        host.nodes().filterIsInstance<Switch>().single().performClick()
        assertEquals(1, Projects.read(host).projects.single().selected.size)
        host.press("预览指令")
        val expected = Projects.read(host).projects.single().prompt()
        assertTrue(host.nodes().filterIsInstance<TextView>().any { it.text.toString() == expected })
        host.press("使用此项目")
        assertEquals("测试项目",Projects.read(host).current!!.name)
        controller.pause().stop().destroy()
        val next=Robolectric.buildActivity(ProjectActivity::class.java).setup()
        next.get().press("切回普通语音")
        assertNull(Projects.read(app).current)
        assertEquals(expected, Projects.read(app).projects.single().prompt())
        next.pause().stop().destroy()
    }
    @Test fun reviewIncludesOnlyExplicitlyEnabledContent() {
        val controller=Robolectric.buildActivity(Activity::class.java).setup()
        val host=controller.get()
        host.setTheme(R.style.App)
        val p=Workspace.example()
        var started:LaunchText?=null
        val dialog=StartReview.show(host,p) { started=it }
        val all=dialog.window!!.decorView.tree()
        val positive=dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        assertTrue(positive.isEnabled)
        assertNull(started)
        val box=all.filterIsInstance<CheckBox>().single()
        box.performClick()
        assertFalse(positive.isEnabled)
        val entry=all.filterIsInstance<EditText>().single()
        entry.setText("x".repeat(8192))
        assertFalse(positive.isEnabled)
        entry.setText("检查进度")
        assertTrue(positive.isEnabled)
        positive.performClick()
        assertEquals(p.prompt("检查进度"),started!!.typedTask)
        assertFalse(started!!.text.contains(p.skills.last().text))
        assertEquals("",started!!.voiceContext)
        controller.pause().stop().destroy()
    }
    @Test fun projectHomeRequiresExplicitConfirmation() {
        val app=RuntimeEnvironment.getApplication()
        val p=Workspace.example()
        Projects.save(app,ProjectBook(listOf(p),p.id))
        app.getSharedPreferences("setup",0).edit().putBoolean("welcomed",true).putBoolean("finished",true).commit()
        app.getSharedPreferences("account",0).edit().putString("session","test-only").commit()
        val controller=Robolectric.buildActivity(MainActivity::class.java).setup()
        val host=controller.get()
        assertTrue(host.nodes().filterIsInstance<TextView>().any { it.text.contains(p.name) })
        host.press("Start")
        val review=ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(review.isShowing)
        assertTrue(review.window!!.decorView.tree().filterIsInstance<TextView>().any { it.text.toString()==p.prompt() })
        review.cancel()
        assertTrue(host.nodes().filterIsInstance<Button>().first { it.text=="Start" }.isEnabled)
        controller.pause().stop().destroy()
    }
    @Test fun editDraftSurvivesRotationAndCancel() {
        val controller=Robolectric.buildActivity(ProjectActivity::class.java).setup()
        controller.get().press("＋ 新建项目")
        controller.get().nodes().filterIsInstance<EditText>().first().setText("未提交的标题")
        controller.recreate()
        assertEquals("未提交的标题",controller.get().nodes().filterIsInstance<EditText>().first().text.toString())
        controller.get().press("取消")
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(dialog.isShowing)
        assertFalse(Projects.read(controller.get()).projects.any { it.name == "未提交的标题" })
        controller.pause().stop().destroy()
    }
    @Test fun markdownPickerImportsDisabledSkillAndRules() {
        val app=RuntimeEnvironment.getApplication()
        val p=Workspace("文件测试","原有规则")
        Projects.save(app,ProjectBook(listOf(p),p.id))
        val controller=Robolectric.buildActivity(ProjectActivity::class.java).setup()
        val host=controller.get()
        host.press("管理")
        fun pickFile(button: String, file: String, text: String, expected: String) {
            val uri=Uri.parse("content://example.documents/project/$file")
            shadowOf(host.contentResolver).registerInputStreamSupplier(uri) { text.byteInputStream() }
            host.press(button)
            val request=shadowOf(host).nextStartedActivityForResult
            assertEquals(Intent.ACTION_OPEN_DOCUMENT,request.intent.action)
            shadowOf(host).receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(uri))
            val main=shadowOf(Looper.getMainLooper())
            for (i in 0..100) {
                main.idle()
                if (host.nodes().filterIsInstance<EditText>().any { it.text.toString() == expected }) break
                Thread.sleep(10)
            }
            assertTrue(host.nodes().filterIsInstance<EditText>().any { it.text.toString() == expected })
        }
        pickFile("导入 .md","SKILL.md","---\nname: 每日检查\n---\n# 任务\n检查奖励", "每日检查")
        assertTrue(Projects.read(host).current!!.skills.isEmpty())
        host.press("保存")
        assertFalse(Projects.read(host).current!!.skills.single().enabled)
        pickFile("导入规则","AGENTS.md","新的规则","新的规则")
        assertEquals("原有规则",Projects.read(host).current!!.rules)
        host.press("保存")
        assertEquals("新的规则",Projects.read(host).current!!.rules)
        controller.pause().stop().destroy()
    }
    @Test fun offlineProjectEntryExistsBeforeSignIn() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("setup",0).edit().putBoolean("welcomed",true).commit()
        app.getSharedPreferences("account",0).edit().clear().commit()
        val controller=Robolectric.buildActivity(MainActivity::class.java).setup()
        val home=controller.get()
        home.press("项目与技能 · 离线设置")
        assertEquals(ProjectActivity::class.java.name, shadowOf(home).nextStartedActivity.component!!.className)
        controller.pause().stop().destroy()
    }
}
