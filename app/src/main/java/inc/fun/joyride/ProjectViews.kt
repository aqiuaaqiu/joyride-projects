package inc.`fun`.joyride

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import androidx.core.widget.doAfterTextChanged
import inc.`fun`.joyride.art.dp

internal const val INK = -0x80904
internal val SOFT = 0xffb3bbca.toInt()
internal val BLUE = 0xff93caff.toInt()
internal val RED = 0xffffa09b.toInt()
internal val PANEL = 0xff1b1d23.toInt()
internal fun Context.shape(color: Int, radius: Int = 16, border: Int? = null) =
    GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(color)
        if (border != null) setStroke(dp(1), border)
    }
internal fun Context.stack(padding: Int = 0, color: Int? = null) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    val p = dp(padding)
    setPadding(p, p, p, p)
    if (color != null) background = shape(color, 20)
}
internal fun LinearLayout.line(v: View, gap: Int = 0) {
    addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(gap) })
}
internal fun Context.words(value: String, size: Int = 15, color: Int = SOFT, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) 650 else 400, false)
        setLineSpacing(dp(2).toFloat(), 1f)
    }
internal fun Context.tap(label: String, primary: Boolean = false, danger: Boolean = false, action: () -> Unit) =
    Button(this).apply {
        text = label
        textSize = 15f
        typeface = Typeface.create(Typeface.DEFAULT, 600, false)
        minWidth = 0
        minimumWidth = 0
        minimumHeight = dp(48)
        isAllCaps = false
        letterSpacing = 0f
        stateListAnimator = null
        setPadding(dp(9), dp(9), dp(9), dp(9))
        setTextColor(when { danger -> RED; primary -> Color.BLACK; else -> INK })
        background = RippleDrawable(ColorStateList.valueOf(0x33559dff),
            shape(if (primary) BLUE else 0xff2a2e37.toInt(), 14), null)
        filterTouchesWhenObscured = true
        setOnClickListener { action() }
    }
internal fun Context.pair(first: View, second: View) = LinearLayout(this).apply {
    gravity = Gravity.CENTER_VERTICAL
    addView(first, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(5) })
    addView(second, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(5) })
}
internal fun Context.entry(hintText: String, initial: String, lines: Int = 1) = EditText(this).apply {
    hint = hintText
    contentDescription = hintText
    setText(initial)
    setTextColor(INK)
    setHintTextColor(0xff989eaa.toInt())
    typeface = Typeface.DEFAULT
    textSize = 16f
    inputType = InputType.TYPE_CLASS_TEXT or if (lines > 1) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0
    if (lines == 1) setSingleLine() else {
        minLines = lines
        gravity = Gravity.START or Gravity.TOP
    }
    minimumHeight = dp(50)
    setPadding(dp(13), dp(12), dp(13), dp(12))
    background = shape(0xff101217.toInt(), 12, 0xff404550.toInt())
    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    filterTouchesWhenObscured = true
}
internal data class LaunchText(val text: String = "", val voice: Boolean = true) {
    val typedTask get() = if (voice) "" else text
    val voiceContext get() = if (voice) text else ""
}

internal object StartReview {
    fun show(host: Activity, project: Workspace, begin: (LaunchText) -> Unit): AlertDialog = with(host) {
        val form = stack(18)
        val task = entry("本次任务（留空则等待语音）", "", 2)
        val textOnly = CheckBox(host).apply {
            text = "仅文字执行，不使用麦克风"
            setTextColor(INK)
            minHeight = dp(48)
            filterTouchesWhenObscured = true
        }
        val meter = words("", 13)
        val preview = words("", 14, INK).apply {
            setTextIsSelectable(true)
            background = shape(0xff15161a.toInt())
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        form.line(words("本次会发送下方文本和屏幕画面给 ChatGPT。语音模式还会共享麦克风。请先核对内容。", 14))
        form.line(task, 12)
        form.line(textOnly)
        form.line(meter, 4)
        form.line(preview, 10)
        val d = AlertDialog.Builder(host).setTitle(project.name)
            .setView(ScrollView(host).apply { addView(form, MATCH_PARENT, WRAP_CONTENT) })
            .setNegativeButton("取消", null).setPositiveButton("确认启动", null).show()
        val yes = d.getButton(AlertDialog.BUTTON_POSITIVE)
        yes.filterTouchesWhenObscured = true
        fun render() {
            val oneOff = task.text.toString()
            val content = project.prompt(oneOff)
            val size = content.length
            val problem = when {
                size > Workspace.LIMIT -> "超出 ${size - Workspace.LIMIT} 个字符，请停用部分技能或精简规则"
                textOnly.isChecked && oneOff.isBlank() -> "仅文字模式需要填写本次任务"
                else -> null
            }
            yes.isEnabled = problem == null
            meter.text = problem ?: "发送预览   ·   ${project.selected.size} 项技能   ·   $size / ${Workspace.LIMIT}"
            meter.setTextColor(if (problem == null) BLUE else RED)
            preview.text = content
        }
        task.doAfterTextChanged { render() }
        textOnly.setOnCheckedChangeListener { _, _ -> render() }
        yes.setOnClickListener {
            if (!yes.isEnabled) return@setOnClickListener
            val snapshot = LaunchText(preview.text.toString(), !textOnly.isChecked)
            d.dismiss()
            begin(snapshot)
        }
        render()
        d
    }
}
