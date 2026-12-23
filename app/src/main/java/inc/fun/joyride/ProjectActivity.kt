package inc.`fun`.joyride

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.*
import android.view.WindowInsets
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import inc.`fun`.joyride.art.dp
import kotlinx.coroutines.*

/** Local editor. Only user-picked documents are opened. No URI permission is retained. */
class ProjectActivity : ComponentActivity() {
    private lateinit var page: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var book: ProjectBook
    private var projectId: String? = null
    private var mode = "list"
    private var skillId: String? = null
    private var importing = ""
    private var exporting: String? = null
    private var name: EditText? = null
    private var body: EditText? = null
    private var draftName = ""
    private var draftBody = ""
    private var busy = false
    private val scope = MainScope()
    private val project get() = book.projects.firstOrNull { it.id == projectId }
    private val isEditor get() = mode in listOf("project", "skill")

    private val open = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readDocument(uri)
    }
    private val saveFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val p = book.projects.firstOrNull { it.id == exporting }
        if (uri != null && p != null && uri.scheme == "content") {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val data = Projects.export(p).toByteArray()
                        checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { it.write(data) }
                    }
                    note("项目已导出")
                } catch (e: Exception) { if (isActive) note("导出失败，请换一个可写入的位置") }
            }
        }
        exporting = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { book = Projects.read(this) } catch (_: Exception) {
            note("项目数据无法读取，原数据已保留"); finish(); return
        }
        savedInstanceState?.let {
            projectId = it.getString("project")
            mode = it.getString("mode") ?: "list"
            skillId = it.getString("skill")
            importing = it.getString("import").orEmpty()
            exporting = it.getString("export")
            draftName = it.getString("name").orEmpty()
            draftBody = it.getString("body").orEmpty()
        }
        scroll = ScrollView(this).apply {
            setBackgroundColor(0xff0c0e12.toInt())
            isFillViewport = true
            setOnApplyWindowInsetsListener { v, insets ->
                val padding = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                val side = ((windowManager.currentWindowMetrics.bounds.width() - padding.left - padding.right - dp(620)) / 2).coerceAtLeast(0)
                v.setPadding(padding.left + side, padding.top, padding.right + side, padding.bottom)
                insets
            }
        }
        page = stack(20)
        scroll.addView(page, MATCH_PARENT, WRAP_CONTENT)
        setContentView(scroll)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = back()
        })
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("project", projectId)
        outState.putString("mode", mode)
        outState.putString("skill", skillId)
        outState.putString("import", importing)
        outState.putString("export", exporting)
        outState.putString("name", name?.text?.toString()?.take(128))
        outState.putString("body", body?.text?.toString()?.take(Workspace.LIMIT + 1))
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    private fun note(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun change(f: () -> ProjectBook): Boolean = try {
        val next = f()
        Projects.save(this, next)
        book = next
        true
    } catch (e: IllegalArgumentException) { note(e.message ?: "无法保存"); false }
    private fun confirm(title: String, msg: String, label: String, action: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(msg)
            .setNegativeButton("取消", null).setPositiveButton(label) { _, _ -> action() }.show()
    }
    private fun back() {
        if (busy) { note("正在读取文件"); return }
        when {
            isEditor -> {
                val source = project?.skills?.find { it.id == skillId }
                val originalName = if (mode == "skill") source?.name else project?.name
                val originalText = if (mode == "skill") source?.text else project?.rules
                if (originalName.orEmpty() != name?.text?.toString() || originalText.orEmpty() != body?.text?.toString())
                    confirm("放弃未保存的修改？", "已保存的内容会保留。", "放弃") { navigate(project) }
                else navigate(project)
            }
            mode == "preview" -> navigate(project)
            project != null -> navigate(null)
            else -> finish()
        }
    }
    private fun navigate(p: Workspace?, next: String = if (p == null) "list" else "detail",
                         skill: Guide? = null, text: String? = null) {
        if (busy) return
        projectId = p?.id
        mode = next
        skillId = skill?.id
        draftName = (if (mode == "skill") skill?.name else p?.name).orEmpty()
        draftBody = text ?: (if (mode == "skill") skill?.text else p?.rules).orEmpty()
        render()
    }
    private fun render() {
        name = null; body = null
        page.removeAllViews()
        val p = project
        page.line(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ImageButton(this@ProjectActivity).apply {
                setImageResource(R.drawable.back)
                setBackgroundResource(R.drawable.more_background)
                contentDescription = "返回"
                setOnClickListener { back() }
            }, dp(48), dp(48))
            addView(words(when (mode) {
                "skill" -> "技能编辑"
                "project" -> if (p == null) "新建项目" else "项目规则"
                "preview" -> "指令预览"
                "detail" -> "项目设置"
                else -> "项目与技能"
            }, 23, INK, true).apply { setPadding(dp(12),0,0,0); isAccessibilityHeading = true })
        })
        when {
            isEditor -> editor(p)
            p != null && mode == "preview" -> preview(p)
            p != null -> detail(p)
            else -> listProjects()
        }
        scroll.post { scroll.scrollTo(0, 0) }
    }
    private fun listProjects() {
        page.line(words("项目保存在本机。启动前可预览规则和已启用的技能，确认后才会发给 ChatGPT。", 14), 16)
        page.line(pair(tap("＋ 新建项目", true) { navigate(null, "project") },
            tap("导入项目") { pick("backup") }), 18)
        val current = book.current
        page.line(words(if (current == null) "当前使用普通语音" else "当前使用 · " + current.name, 15, BLUE, true), 24)
        if (current != null) page.line(tap("切回普通语音") {
            if (change { book.copy(active = null) }) { note("本次不加载项目"); finish() }
        }, 10)
        book.projects.forEach { p ->
            val active = current?.id == p.id
            val card = stack(16, PANEL)
            card.line(words(p.name, 19, INK, true))
            card.line(words("${p.selected.size} / ${p.skills.size} 项技能已启用", 13, if (active) BLUE else SOFT), 3)
            card.line(words(p.rules.ifBlank { "尚未填写项目规则" }, 14).apply {
                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            }, 10)
            card.line(pair(tap("管理") { navigate(p) }, tap(if (active) "已选用 · 返回" else "使用此项目", true) { use(p) }), 14)
            page.line(card, 14)
        }
        page.line(words("导入项目使用本应用导出的 JSON 文件。导入 SKILL.md 或 AGENTS.md 请进入具体项目。", 13), 18)
    }
    private fun use(p: Workspace) {
        if (p.prompt().length > Workspace.LIMIT) {
            note("指令过长，请精简规则或停用部分技能"); navigate(p); return
        }
        if (change { book.copy(active = p.id) }) {
            note("已选用「${p.name}」")
            finish()
        }
    }
    private fun detail(p: Workspace) {
        page.line(words(p.name, 25, INK, true), 18)
        val card = stack(16, PANEL)
        card.line(words("项目规则", 16, BLUE, true))
        card.line(words(p.rules.ifBlank { "在这里写长期使用的操作规则" }, 15, INK).apply {
            maxLines = 5; ellipsize = android.text.TextUtils.TruncateAt.END
        }, 8)
        card.line(pair(tap("编辑规则") { navigate(p, "project") }, tap("导入规则") { pick("rules") }), 14)
        page.line(card, 14)
        page.line(words("技能   ${p.selected.size} / ${p.skills.size}", 18, INK, true), 24)
        page.line(words("只读取 Markdown 文本，不执行脚本。导入后请检查内容并手动开启。", 13), 6)
        page.line(pair(tap("＋ 新建技能") { navigate(p, "skill") }, tap("导入 .md") { pick("skill") }), 12)
        p.skills.forEach { s ->
            val item = stack(14, PANEL)
            val toggle = Switch(this).apply {
                text = s.name
                textSize = 16f
                minHeight = dp(48)
                switchPadding = dp(10)
                setTextColor(INK)
                isChecked = s.enabled
                filterTouchesWhenObscured = true
                setOnCheckedChangeListener { _, on ->
                    val next = p.put(s.copy(enabled = on))
                    if (on && next.prompt().length > Workspace.LIMIT) note("启用后指令超过 8192 个字符，请先精简内容")
                    else change { book.put(next) }
                    val position = scroll.scrollY
                    render()
                    scroll.post { scroll.scrollTo(0, position) }
                }
            }
            item.line(toggle)
            item.line(words(s.text, 14).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, 4)
            item.line(pair(tap("查看与编辑") { navigate(p, "skill", s) }, tap("移除", danger = true) {
                confirm("移除技能？", s.name, "移除") {
                    if (change { book.put(p.remove(s)) }) render()
                }
            }), 12)
            page.line(item, 12)
        }
        val count = p.prompt().length
        page.line(words("启动指令   $count / 8192", 14, if (count > Workspace.LIMIT) RED else SOFT), 20)
        page.line(pair(tap("预览指令") { navigate(p, "preview") }, tap("使用此项目", true) { use(p) }), 10)
        page.line(pair(tap("导出项目") {
            exporting = p.id
            saveFile.launch("Joyride-" + p.name.replace('/', '-') + ".json")
        }, tap("删除项目", danger = true) {
            confirm("删除「${p.name}」？", "将移除本机的项目规则和所有技能。", "删除") {
                if (change { book.remove(p) }) navigate(null)
            }
        }), 14)
    }

    private fun preview(p: Workspace) {
        page.line(words("只包含项目规则和已启用的技能。点击 Start 时还能补充本次任务。", 14), 16)
        page.line(words(p.prompt(), 15, INK).apply {
            setTextIsSelectable(true); background = shape(PANEL)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }, 16)
        page.line(tap("使用此项目", true) { use(p) }, 16)
    }
    private fun editor(p: Workspace?) {
        val skill = mode == "skill"
        val title = entry(if (skill) "技能名称" else "项目名称", draftName)
        val text = entry(if (skill) "适用场景、执行步骤和停止条件" else "每次启动都要遵守的规则，可留空", draftBody, 7)
        name = title; body = text
        page.line(words(if (skill) "技能名称" else "项目名称", 14, BLUE, true), 20)
        page.line(title, 8)
        page.line(words(if (skill) "技能说明  ·  Markdown" else "项目规则  ·  AGENTS.md", 14, BLUE, true), 18)
        page.line(text, 8)
        val help = words("", 13)
        fun hint() {
            val count = text.text.length
            help.text = "$count / 8192   ·   " + if (skill) "新技能保存后需要手动启用" else "请勿填写密钥、密码或验证码"
            help.setTextColor(if (count > Workspace.LIMIT) RED else SOFT)
        }
        text.doAfterTextChanged { hint() }
        hint()
        page.line(help, 10)
        page.line(tap("保存", true) {
            val ok = change {
                val n = Workspace.checkedName(title.text.toString())
                val t = Workspace.checkedBody(text.text.toString(), !skill)
                if (skill && p != null) {
                    val existing = p.skills.find { it.id == skillId }
                    require(p.skills.none { it.id != skillId && it.name.equals(n, true) }) { "已有同名技能，请换个名称" }
                    val updated = existing?.copy(name = n, text = t) ?: Guide(n, t)
                    book.put(p.put(updated))
                } else {
                    val updated = p?.copy(name = n, rules = t) ?: Workspace(n, t)
                    val next = book.put(updated)
                    projectId = updated.id
                    next
                }
            }
            if (ok) navigate(project)
        }, 16)
        page.line(tap("取消") { back() }, 10)
    }

    private fun pick(kind: String) {
        if (busy) return
        importing = kind
        try { open.launch(arrayOf("*/*")) }
        catch (_: android.content.ActivityNotFoundException) { note("系统文件选择器不可用") }
    }
    private fun readDocument(uri: Uri) {
        if (uri.scheme != "content" || busy) { note("请使用系统文件选择器选择本地文件"); return }
        val kind = importing
        val target = project
        if (kind !in listOf("rules","skill","backup") || (kind != "backup" && target == null)) return
        busy = true
        page.isEnabled = false
        scope.launch {
            try {
                val (fileName, raw) = withContext(Dispatchers.IO) {
                    val filename = runCatching {
                        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                            if (it.moveToFirst()) it.getString(0) else null
                        }
                    }.getOrNull() ?: uri.lastPathSegment.orEmpty()
                    val ext = filename.substringAfterLast('.', "").lowercase()
                    require(if (kind == "backup") ext == "json" else ext in listOf("md","markdown","txt")) {
                        if (kind == "backup") "请选择项目 JSON 文件" else "请选择 .md、.markdown 或 .txt 文件"
                    }
                    val data = checkNotNull(contentResolver.openInputStream(uri)).use {
                        Projects.readUtf8(it, if (kind == "backup") 2_000_000 else 65536)
                    }
                    filename to data
                }
                busy = false
                if (isFinishing || isDestroyed || projectId != target?.id) return@launch
                when (kind) {
                    "backup" -> {
                        val imported = Projects.importProject(raw)
                        var next = imported
                        var i = 2
                        while (book.projects.any { it.name.equals(next.name, true) })
                            next = imported.copy(name = imported.name.take(38) + " (${i++})")
                        val p = next
                        confirm("导入「${p.name}」？", "包含 ${p.skills.size} 项技能。导入后技能全部关闭，请检查内容再启用。", "导入") {
                            if (change { book.put(p) }) navigate(p)
                        }
                    }
                    "rules" -> navigate(target, "project", text = Workspace.checkedBody(raw, false))
                    "skill" -> navigate(target, "skill", Guide(Projects.skillName(raw, fileName), Workspace.checkedBody(raw, false)))
                }
            } catch (e: IllegalArgumentException) {
                if (isActive) note(e.message ?: "内容无法导入")
            } catch (e: Exception) {
                if (isActive) note("无法读取文件，请确认文件为有效的 UTF-8 文本或项目备份")
            } finally {
                busy = false
                page.isEnabled = true
            }
        }
    }
}
