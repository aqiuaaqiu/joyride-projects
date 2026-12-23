package inc.`fun`.joyride

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.core.widget.doAfterTextChanged
import inc.`fun`.joyride.art.dp

internal object TimerSettings {
    private const val KEY = "minutes"
    private fun prefs(context: Context) = context.getSharedPreferences("session_timer", Context.MODE_PRIVATE)
    fun read(context: Context): Int =
        SessionDuration.checked(prefs(context).getInt(KEY, SessionDuration.DEFAULT_MINUTES))

    fun show(activity: Activity, onSaved: () -> Unit): AlertDialog = with(activity) {
        val primary = 0xff91c9ff.toInt()
        val textColor = 0xffe6e6e6.toInt()
        val hintColor = 0xffbec3cc.toInt()
        val current = read(activity)
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        val field = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            imeOptions = EditorInfo.IME_ACTION_DONE
            setSingleLine()
            setText(current.toString())
            setSelectAllOnFocus(true)
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            contentDescription = getString(R.string.timer_title)
            filterTouchesWhenObscured = true
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        val units = TextView(activity).apply {
            setText(R.string.timer_unit)
            setTextColor(textColor)
            textSize = 16f
            setPadding(dp(10), 0, dp(4), 0)
        }
        val input = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(field, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(units, WRAP_CONTENT, WRAP_CONTENT)
        }
        val row = LinearLayout(activity).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        val chips = SessionDuration.presets.associateWith { value ->
            Button(activity).apply {
                text = value.toString()
                textSize = 16f
                isAllCaps = false
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0f
                minWidth = 0
                minimumWidth = 0
                setPadding(0, dp(5), 0, dp(5))
                minHeight = dp(48)
                stateListAnimator = null
                contentDescription = getString(R.string.timer_label, value)
                filterTouchesWhenObscured = true
                setOnClickListener {
                    field.setText(value.toString())
                    field.selectAll()
                }
                row.addView(this, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                    marginStart = dp(3)
                    marginEnd = dp(3)
                })
            }
        }
        val help = TextView(activity).apply {
            textSize = 14f
            setLineSpacing(dp(2).toFloat(), 1f)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        body.addView(input, MATCH_PARENT, WRAP_CONTENT)
        body.addView(row, MATCH_PARENT, WRAP_CONTENT)
        body.addView(help, MATCH_PARENT, WRAP_CONTENT)
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.timer_title)
            .setView(ScrollView(activity).apply { addView(body, MATCH_PARENT, WRAP_CONTENT) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.timer_save, null)
            .show()
        val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        fun refreshSelection() {
            val choice = SessionDuration.parse(field.text.toString())
            val valid = choice != null
            save.isEnabled = valid
            help.setText(if (valid) R.string.timer_help else R.string.timer_invalid)
            help.setTextColor(if (valid) hintColor else 0xffffada7.toInt())
            for ((value, chip) in chips) {
                val selected = value == choice
                chip.isSelected = selected
                chip.setTextColor(if (selected) Color.BLACK else textColor)
                val shape = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (selected) primary else 0xff36383e.toInt())
                }
                chip.background = RippleDrawable(ColorStateList.valueOf(0x33ffffff), shape, null)
            }
        }
        save.filterTouchesWhenObscured = true
        save.setOnClickListener {
            val minutes = SessionDuration.parse(field.text.toString()) ?: return@setOnClickListener
            prefs(activity).edit().putInt(KEY, minutes).apply()
            dialog.dismiss()
            onSaved()
        }
        field.doAfterTextChanged { refreshSelection() }
        field.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_DONE) false else {
                if (save.isEnabled) save.performClick()
                true
            }
        }
        refreshSelection()
        dialog
    }
}
