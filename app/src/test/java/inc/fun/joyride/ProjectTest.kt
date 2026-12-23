package inc.`fun`.joyride

import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayInputStream

class ProjectTest {
    @Test fun isolationAndDelete() {
        val a = Workspace("A","A-rule",listOf(Guide("只读","skill-a",true),Guide("隐藏","SKIP")))
        val b = Workspace("B","B-rule")
        val book = ProjectBook.decode(ProjectBook(listOf(a,b), a.id).encode())
        assertEquals(a, book.current)
        val preview = book.current!!.prompt("check now")
        assertTrue(preview.contains("A-rule") && preview.contains("skill-a") && preview.endsWith("check now"))
        assertFalse(preview.contains("SKIP") || preview.contains("B-rule"))
        assertNull(book.remove(a).current)
        assertEquals(a, book.remove(b).current)
        assertTrue(book.copy(active = b.id).current!!.prompt().contains("B-rule"))
        assertFalse(book.encode().contains("check now"))
    }
    @Test fun backupCannotEnableToolsOrOverwriteExistingIds() {
        val a = Workspace.example()
        val b = Projects.importProject(Projects.export(a))
        assertNotEquals(a.id, b.id)
        assertNotEquals(a.skills.first().id, b.skills.first().id)
        assertTrue(b.selected.isEmpty())
        assertEquals(a.rules,b.rules)
        assertEquals(a.skills.map { it.text },b.skills.map { it.text })
        assertTrue(runCatching { Projects.importProject("{}") }.isFailure)
    }
    @Test fun markdownHandlesBomAndFrontMatter() {
        val raw = "\uFEFF---\r\nname: '阵容策略'\r\n---\r\n# 标题\n- 不付费"
        val text=Projects.readUtf8(raw.byteInputStream())
        assertFalse(text.contains('\r') || text.startsWith('\uFEFF'))
        assertEquals("阵容策略",Projects.skillName(text,"SKILL.md"))
        assertEquals("标题",Projects.skillName("# 标题\n内容","SKILL.md"))
        assertEquals("hello",Projects.skillName("内容","hello.md"))
        assertTrue(runCatching { Projects.readUtf8(ByteArrayInputStream(byteArrayOf(0xc3.toByte(),0x28))) }.isFailure)
        assertTrue(runCatching { Projects.readUtf8("a".repeat(65537).byteInputStream()) }.isFailure)
    }
    @Test fun modesNeverLeakIntoOneAnother() {
        val a=LaunchText("语音项目",true)
        val b=LaunchText("纯文字",false)
        assertEquals("",a.typedTask); assertEquals("语音项目",a.voiceContext)
        assertEquals("纯文字",b.typedTask); assertEquals("",b.voiceContext)
        assertEquals("",LaunchText().voiceContext); assertEquals("",LaunchText().typedTask)
    }
    @Test fun noTruncationAndValidation() {
        val a=Workspace("边界", "x".repeat(Workspace.LIMIT))
        assertTrue(a.prompt().length > Workspace.LIMIT)
        assertTrue(a.prompt().contains(a.rules))
        for (bad in listOf("","  ","a\nb","a".repeat(49))) assertTrue(runCatching { Workspace.checkedName(bad) }.isFailure)
        for (bad in listOf(" ","\u0000","z".repeat(8193))) assertTrue(runCatching { Workspace.checkedBody(bad,false) }.isFailure)
        assertTrue(runCatching { ProjectBook(listOf(a)).put(Workspace(a.name)) }.isFailure)
    }
    @Test fun updateAndRemoveOnlyTargetSkill() {
        val p=Workspace.example()
        val new=p.put(p.skills.first().copy(enabled = false))
        assertTrue(new.selected.isEmpty())
        assertEquals(2,new.skills.size)
        assertEquals(1,new.remove(new.skills.last()).skills.size)
        assertEquals(1,p.selected.size)
        assertTrue(new.prompt().contains("等待我"))
    }
}
