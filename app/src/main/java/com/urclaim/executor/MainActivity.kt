package com.urclaim.executor

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.*
import org.luaj.vm2.Globals
import org.luaj.vm2.LuaError
import org.luaj.vm2.LuaValue
import org.luaj.vm2.lib.jse.JsePlatform
import java.io.File

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 9, 9)
    private val panel = Color.rgb(25, 25, 25)
    private val red = Color.rgb(229, 9, 20)
    private lateinit var editor: EditText
    private lateinit var output: TextView
    private lateinit var nameInput: EditText
    private lateinit var searchInput: EditText
    private lateinit var scriptsBox: LinearLayout

    private val scriptsDir: File by lazy {
        File(filesDir, "scripts").apply { mkdirs() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        refreshScripts()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(12), dp(14), dp(12), dp(12))
        }

        val title = TextView(this).apply {
            text = "URCLAIM EXECUTOR"
            textSize = 23f
            setTextColor(red)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(12))
        }
        root.addView(title)

        val robloxButton = makeButton("OPEN ROBLOX")
        robloxButton.setOnClickListener { openRoblox() }
        root.addView(robloxButton)

        nameInput = EditText(this).apply {
            hint = "Script name"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(panel)
        }
        root.addView(nameInput, matchWrap())

        editor = EditText(this).apply {
            hint = "(My Script)\n\nCode:\nprint(\"Hello from URCLAIM!\")\n\n////urclaim.script////"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            textSize = 14f
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(panel)
            minLines = 9
            setHorizontallyScrolling(false)
        }
        root.addView(editor, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val keyboardLabel = TextView(this).apply {
            text = "QUICK KEYS"
            setTextColor(red)
            textSize = 12f
            setPadding(0, dp(8), 0, dp(4))
        }
        root.addView(keyboardLabel)

        val keys = listOf("print(\"\")", "local ", "function ", "end", "()", "{}", "[]", " = ", " then", "return")
        val keyRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        keys.chunked(5).forEach { rowKeys ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowKeys.forEach { key ->
                val b = makeButton(key)
                b.textSize = 11f
                b.setOnClickListener { insertAtCursor(key) }
                row.addView(b, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                })
            }
            keyRows.addView(row)
        }
        root.addView(keyRows)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("EXECUTE", "STOP", "SAVE", "CLEAR").forEach { label ->
            val b = makeButton(label)
            actions.addView(b, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                setMargins(dp(2), dp(5), dp(2), dp(5))
            })
            b.setOnClickListener {
                when (label) {
                    "EXECUTE" -> executeScript()
                    "STOP" -> log("Stop control is a placeholder; stopping running Lua is not implemented yet.")
                    "SAVE" -> saveScript()
                    "CLEAR" -> editor.setText("")
                }
            }
        }
        root.addView(actions)

        output = TextView(this).apply {
            text = "Ready. Lua runs inside this app only."
            setTextColor(Color.LTGRAY)
            textSize = 12f
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundColor(panel)
        }
        root.addView(output, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(64)
        ))

        val searchTitle = TextView(this).apply {
            text = "MY SCRIPTS"
            setTextColor(red)
            textSize = 13f
            setPadding(0, dp(8), 0, dp(3))
        }
        root.addView(searchTitle)

        searchInput = EditText(this).apply {
            hint = "Search saved scripts"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(panel)
            addTextChangedListener(SimpleTextWatcher { refreshScripts() })
        }
        root.addView(searchInput, matchWrap())

        scriptsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scriptScroll = ScrollView(this)
        scriptScroll.addView(scriptsBox)
        root.addView(scriptScroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(105)
        ))

        // Compact right-side navigation rail. Each action scrolls to or opens its local feature.
        val rail = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, 0)
        }
        listOf("EDITOR", "SCRIPTS", "ROBLOX").forEach { item ->
            val b = makeButton(item)
            b.setOnClickListener {
                when (item) {
                    "EDITOR" -> editor.requestFocus()
                    "SCRIPTS" -> searchInput.requestFocus()
                    "ROBLOX" -> openRoblox()
                }
            }
            rail.addView(b, LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        root.addView(rail)

        setContentView(root)
    }

    private fun executeScript() {
        val source = extractLua(editor.text.toString())
        if (source == null) {
            log("Format error. Use (Script Name), Code:, then ////urclaim.script////")
            return
        }
        try {
            val globals: Globals = JsePlatform.standardGlobals()
            // Keep scripts inside a restricted Lua environment: no Java bridge, shell, OS, or file APIs.
            listOf("io", "os", "luajava", "package", "dofile", "loadfile", "require").forEach {
                globals.set(it, LuaValue.NIL)
            }
            globals.load(source, "URCLAIM script").call()
            log("Executed successfully in the standalone Lua sandbox.")
        } catch (e: LuaError) {
            log("Lua error: ${e.message}")
        } catch (e: Exception) {
            log("Error: ${e.message}")
        }
    }

    private fun extractLua(raw: String): String? {
        val text = raw.trim()
        val start = text.indexOf("Code:")
        val end = text.lastIndexOf("////urclaim.script////")
        if (!text.startsWith("(") || start < 0 || end <= start) return null
        val headerEnd = text.indexOf(')')
        if (headerEnd < 1 || headerEnd > start) return null
        return text.substring(start + "Code:".length, end).trim()
    }

    private fun saveScript() {
        val raw = editor.text.toString()
        val lua = extractLua(raw)
        if (lua == null) {
            log("Cannot save: script wrapper is incomplete.")
            return
        }
        val name = (nameInput.text.toString().ifBlank {
            raw.substringAfter("(").substringBefore(")").ifBlank { "My Script" }
        }).replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "My Script" }
        try {
            File(scriptsDir, "${name}.urclaim.script").writeText(raw)
            log("Saved ${name}.urclaim.script")
            refreshScripts()
        } catch (e: Exception) {
            log("Save failed: ${e.message}")
        }
    }

    private fun refreshScripts() {
        if (!::scriptsBox.isInitialized) return
        scriptsBox.removeAllViews()
        val filter = if (::searchInput.isInitialized) searchInput.text.toString().trim() else ""
        val files = scriptsDir.listFiles()?.filter {
            it.isFile && it.name.endsWith(".urclaim.script") &&
                it.name.contains(filter, ignoreCase = true)
        }?.sortedBy { it.name } ?: emptyList()
        files.forEach { file ->
            val b = makeButton(file.name)
            b.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            b.setOnClickListener {
                try {
                    val raw = file.readText()
                    editor.setText(raw)
                    nameInput.setText(file.name.removeSuffix(".urclaim.script"))
                    log("Loaded ${file.name}")
                } catch (e: Exception) {
                    log("Load failed: ${e.message}")
                }
            }
            scriptsBox.addView(b, matchWrap())
        }
        if (files.isEmpty()) {
            scriptsBox.addView(TextView(this).apply {
                text = "No saved scripts yet."
                setTextColor(Color.GRAY)
                textSize = 12f
            })
        }
    }

    private fun openRoblox() {
        val launch = packageManager.getLaunchIntentForPackage("com.roblox.client")
        if (launch == null) {
            log("Roblox is not installed. Install it from the official Play Store.")
            return
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
    }

    private fun insertAtCursor(value: String) {
        val start = editor.selectionStart.coerceAtLeast(0)
        val end = editor.selectionEnd.coerceAtLeast(0)
        editor.text.replace(minOf(start, end), maxOf(start, end), value)
        editor.setSelection((minOf(start, end) + value.length).coerceAtMost(editor.text.length))
        editor.requestFocus()
    }

    private fun log(message: String) {
        output.text = message
    }

    private fun makeButton(label: String): Button = Button(this).apply {
        text = label
        setTextColor(Color.WHITE)
        setBackgroundColor(red)
        isAllCaps = false
        textSize = 13f
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { setMargins(0, dp(3), 0, dp(4)) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private class SimpleTextWatcher(private val changed: () -> Unit) : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = changed()
        override fun afterTextChanged(s: Editable?) = Unit
    }
}
