package com.vistaar.tv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Search with the system keyboard (d-pad and a phone remote both type into it). */
class SearchActivity : Activity(), RemoteText {
    override fun onRemoteText(s: String) {
        if (!::queryText.isInitialized) { query = s.take(40); return }
        queryText.setText(s.take(40)); queryText.setSelection(queryText.text.length) // the text watcher updates the results
    }
    private lateinit var header: Header
    private lateinit var queryText: android.widget.EditText
    private lateinit var results: RecyclerView
    private lateinit var adapter: GridAdapter
    private lateinit var heading: TextView
    private lateinit var none: TextView
    private lateinit var recentRow: LinearLayout
    private var query = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        if (!Store.hasAccess) { startActivity(Intent(this, SplashActivity::class.java)); finish(); return }
        header = Header(this, SearchActivity::class.java)

        queryText = android.widget.EditText(this).apply {
            hint = "Channels, shows, sports"
            setHintTextColor(N.DIM)
            setTextColor(N.TEXT)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(36).toFloat())
            background = null
            maxLines = 1
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            includeFontPadding = false
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    query = s?.toString() ?: ""
                    update()
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                    val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                    imm.hideSoftInputFromWindow(windowToken, 0)
                    true
                } else false
            }
        }
        val box = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(px(24), 0, px(24), 0); background = rr(N.SURFACE, px(20), 0x995AA9FF.toInt(), px(2))
            addView(icon(R.drawable.ic_search, 30, N.MUTED), LinearLayout.LayoutParams(px(30), px(30)).apply { marginEnd = px(16) })
            addView(queryText, LinearLayout.LayoutParams(-1, -2).apply { marginStart = px(4) })
        }
        queryText.setOnFocusChangeListener { _, f ->
            box.background = rr(if (f) N.TEXT else N.SURFACE, px(20), if (f) 0 else 0x995AA9FF.toInt(), if (f) 0 else px(2))
            (box.getChildAt(0) as android.widget.ImageView).setColorFilter(if (f) N.INK else N.MUTED)
            queryText.setTextColor(if (f) N.INK else N.TEXT)
            queryText.setHintTextColor(if (f) N.INK2 else N.DIM)
            if (f) {
                val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                imm.showSoftInput(queryText, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            }
        }

        recentRow = LinearLayout(this).apply { noClip() }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; noClip()
            addView(box, LinearLayout.LayoutParams(-1, px(88)))
            addView(txt("RECENT", 18, N.MUTED, 500).apply { letterSpacing = 0.08f }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(40) })
            addView(recentRow, LinearLayout.LayoutParams(-1, px(60)).apply { topMargin = px(12) })
        }
        heading = txt("", 30, N.TEXT, 600)
        none = txt("", 28, N.MUTED).apply { visibility = View.GONE }
        adapter = GridAdapter(this, 320, 180, { open(it) }, { Catalog.toggleFav(it.id); adapter.notifyDataSetChanged() })
        results = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(context, 3); this.adapter = this@SearchActivity.adapter; itemAnimator = null
            noClip(); setPadding(0, px(8), 0, px(80))
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(N.BG); noClip()
            addView(left, FrameLayout.LayoutParams(px(612), -1).apply { setMargins(px(96), px(160), 0, 0) })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL; noClip()
                addView(heading); addView(none, LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(24) })
                addView(results, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = px(16) })
            }, FrameLayout.LayoutParams(-1, -1).apply { setMargins(px(780), px(160), px(88), px(40)) })
            addView(header.view, header.layoutParams())
        })
    }

    override fun onResume() {
        super.onResume()
        if (!Store.hasAccess) return
        Catalog.onChange = { header.update(); update() }
        Catalog.start(false); update()
    }

    override fun onPause() { super.onPause(); Catalog.onChange = null }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        if (imm.isAcceptingText) {
            imm.hideSoftInputFromWindow(currentFocus?.windowToken ?: window.decorView.windowToken, 0)
        } else {
            confirmExit()
        }
    }

    private fun recentQueries() = Store.prefs.getString("queries", "")!!.split("|").filter { it.isNotBlank() }

    private fun open(ch: Channel) {
        if (query.isNotBlank()) Store.prefs.edit().putString("queries", (listOf(query.trim()) + recentQueries().filter { it != query.trim() }).take(5).joinToString("|")).apply()
        startActivity(Intent(this, PlayerActivity::class.java).putExtra("id", ch.id))
    }

    private fun update() {
        if (queryText.text.toString() != query) {
            queryText.setText(query)
            queryText.setSelection(query.length)
        }
        val playable = Catalog.playableChannels()
        val hits = if (query.isBlank()) Catalog.favourites().ifEmpty { Catalog.recents() }.ifEmpty { playable.take(9) }
                   else (playable + Catalog.freeChannels()).filter { it.name.contains(query.trim(), ignoreCase = true) || Catalog.label(it).contains(query.trim(), ignoreCase = true) }
        heading.text = if (query.isBlank()) "Suggested for tonight" else "Channels  ·  ${hits.size}"
        none.visibility = if (query.isNotBlank() && hits.isEmpty()) View.VISIBLE else View.GONE
        none.text = if (Catalog.scanning) "No match yet. Still checking which channels your plan includes." else "No matches for “${query.trim()}”. Try a channel name."
        adapter.submit(hits)
        recentRow.removeAllViews()
        recentQueries().forEachIndexed { i, q ->
            recentRow.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; focusSkin(px(30), N.SURFACE, 1.05f); setPadding(px(20), 0, px(20), 0)
                addView(icon(R.drawable.ic_history, 18, N.DIM, "m"), LinearLayout.LayoutParams(px(18), px(18)).apply { marginEnd = px(10) })
                addView(txt(q, 20, N.TEXT2, 500, tag = "p")); setOnClickListener { query = q; update() }
            }, LinearLayout.LayoutParams(-2, px(52)).apply { if (i > 0) marginStart = px(12) })
        }
    }
}
