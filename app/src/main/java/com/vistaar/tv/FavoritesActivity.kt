package com.vistaar.tv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Favourites: a grid of channel cards, with sort and an edit mode that removes channels. */
class FavoritesActivity : Activity() {
    private lateinit var header: Header
    private lateinit var grid: RecyclerView
    private lateinit var adapter: GridAdapter
    private lateinit var count: TextView
    private lateinit var content: View
    private lateinit var empty: View
    private lateinit var sortLabel: TextView
    private lateinit var editLabel: TextView
    private lateinit var editBtn: View
    private lateinit var hint: TextView
    private lateinit var catRow: LinearLayout
    private var sortAlpha = false
    private var editing = false
    private var selectedCategoryName = "All"

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        if (!Store.hasAccess) { startActivity(Intent(this, LoginActivity::class.java)); finish(); return }
        header = Header(this, FavoritesActivity::class.java)
        adapter = GridAdapter(this, 400, 225, { ch -> if (editing) remove(ch) else play(ch) }, { remove(it) })
        grid = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(context, 4); this.adapter = this@FavoritesActivity.adapter; itemAnimator = null
            noClip(); setPadding(px(88), px(8), px(88), px(120))
        }
        count = txt("", 22, N.MUTED)
        sortLabel = txt("Channel order", 20, N.TEXT, 500, tag = "p"); editLabel = txt("Edit", 20, N.TEXT, 500, tag = "p")
        fun pill(label: TextView, ico: Int?, click: () -> Unit) = LinearLayout(this).apply {
            gravity = Gravity.CENTER; focusSkin(px(14), N.SURFACE, 1.04f); setPadding(px(22), 0, px(22), 0)
            if (ico != null) addView(icon(ico, 20, N.TEXT, "p"), LinearLayout.LayoutParams(px(20), px(20)).apply { marginEnd = px(10) })
            addView(label); setOnClickListener { click() }
        }
        editBtn = pill(editLabel, null) { setEditing(!editing) }
        hint = txt("OK to watch  ·  Hold OK to remove", 18, N.DIM)
        
        catRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(px(96), 0, px(96), 0)
            noClip()
        }
        val scrollCat = android.widget.HorizontalScrollView(this).apply {
            addView(catRow, FrameLayout.LayoutParams(-2, -1))
            isHorizontalScrollBarEnabled = false
            noClip()
        }
        
        content = FrameLayout(this).apply {
            noClip()
            addView(LinearLayout(context).apply {
                gravity = Gravity.BOTTOM; setPadding(px(96), 0, px(96), 0)
                addView(LinearLayout(context).apply {
                    gravity = Gravity.BOTTOM
                    addView(txt("Favourites", 48, N.TEXT, 600).apply { letterSpacing = -0.01f })
                    addView(count, LinearLayout.LayoutParams(-2, -2).apply { marginStart = px(20); bottomMargin = px(8) })
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(pill(sortLabel, R.drawable.ic_channels) { sortAlpha = !sortAlpha; refresh() }, LinearLayout.LayoutParams(-2, px(56)))
                addView(editBtn, LinearLayout.LayoutParams(-2, px(56)).apply { marginStart = px(12) })
            }, FrameLayout.LayoutParams(-1, px(60)).apply { topMargin = px(160) })
            addView(scrollCat, FrameLayout.LayoutParams(-1, px(52)).apply { topMargin = px(240) })
            addView(grid, FrameLayout.LayoutParams(-1, -1).apply { topMargin = px(300) })
            addView(hint, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM).apply { setMargins(px(96), 0, 0, px(40)) })
        }
        empty = FrameLayout(this).apply {
            visibility = View.GONE
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                addView(FrameLayout(context).apply {
                    background = rr(N.SURFACE, px(70)); addView(icon(R.drawable.ic_star_outline, 64, N.MUTED), FrameLayout.LayoutParams(px(64), px(64), Gravity.CENTER))
                }, LinearLayout.LayoutParams(px(140), px(140)))
                addView(txt("No favourites yet", 40, N.TEXT, 600), LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(32) })
                addView(txt("Hold OK on any channel to keep it here for quick access.", 24, N.MUTED), LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(12) })
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER; focusSkin(px(14), N.TEXT, 1.04f); setPadding(px(36), 0, px(36), 0)
                    addView(txt("Browse Jio TV", 24, N.INK, 600)); setOnClickListener { goTo(LiveTvActivity::class.java) }
                }, LinearLayout.LayoutParams(-2, px(68)).apply { topMargin = px(40) })
            }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER).apply { topMargin = px(60) })
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(N.BG); noClip(); addView(content); addView(empty); addView(header.view, header.layoutParams())
        })
    }

    override fun onResume() {
        super.onResume()
        if (!Store.hasAccess) return
        Catalog.onChange = { header.update(); refresh() }
        Catalog.start(false); refresh()
    }

    override fun onPause() { super.onPause(); Catalog.onChange = null }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { confirmExit() }

    private fun play(ch: Channel) { startActivity(Intent(this, PlayerActivity::class.java).putExtra("id", ch.id)) }

    private fun remove(ch: Channel) {
        Catalog.toggleFav(ch.id); refresh()
        if (adapter.items.isEmpty()) setEditing(false)
    }

    private fun rebuildTabs(catsList: List<String>) {
        catRow.removeAllViews()
        catsList.forEachIndexed { index, name ->
            val on = name == selectedCategoryName
            val tab = LinearLayout(this).apply {
                gravity = Gravity.CENTER; focusSkin(px(26), if (on) N.SEL else Color.TRANSPARENT, 1.04f); setPadding(px(24), 0, px(24), 0)
                addView(txt(name, 20, if (on) N.TEXT else N.MUTED, 500, tag = if (on) "p" else "s"))
                setOnClickListener { 
                    if (selectedCategoryName != name) { selectedCategoryName = name; refresh() }
                }
            }
            catRow.addView(tab, LinearLayout.LayoutParams(-2, -1).apply { if (index > 0) marginStart = px(12) })
        }
    }

    private fun setEditing(on: Boolean) {
        editing = on; adapter.editing = on; editLabel.text = if (on) "Done" else "Edit"
        hint.text = if (on) "OK removes the channel from Favourites  ·  Done to finish" else "OK to watch  ·  Hold OK to remove"
        adapter.notifyDataSetChanged()
    }

    private fun refresh() {
        val allFavs = Catalog.favourites()
        
        // We will normalize categories by NAME, rather than treating Jio IDs and IPTV lang IDs as separate entities.
        val catsByName = mutableMapOf<String, String>() // Use name as both key (for uniqueness) and value
        
        // 1. Gather all unique category names present in favorites
        allFavs.forEach { ch ->
            val catName = if (ch.id > 0) {
                if (ch.cat in GENRES) GENRES[ch.cat]!! else "Other"
            } else {
                val name = Free.catName(ch.lang)
                if (name == "Free" || name.isBlank()) "Other" else name
            }
            catsByName[catName] = catName
        }

        // 2. Build the sorted list of categories for the tabs
        val catsList = mutableListOf("All")
        // Add all found categories except "Other", sorted alphabetically
        catsList.addAll(catsByName.keys.filter { it != "Other" }.sorted())
        // Add "Other" at the end if it exists
        if ("Other" in catsByName) catsList.add("Other")

        // 3. Ensure selected category is valid
        if (selectedCategoryName !in catsList) selectedCategoryName = "All"
        
        var needsRebuild = catRow.childCount != catsList.size
        if (!needsRebuild) {
            for (i in 0 until catsList.size) {
                val tab = catRow.getChildAt(i) as? LinearLayout
                val tv = tab?.getChildAt(0) as? TextView
                if (tv?.text?.toString() != catsList[i]) {
                    needsRebuild = true
                    break
                }
            }
        }

        if (needsRebuild) {
            catRow.removeAllViews()
            catsList.forEachIndexed { index, name ->
                val on = name == selectedCategoryName
                val tab = LinearLayout(this).apply {
                    gravity = Gravity.CENTER; focusSkin(px(26), if (on) N.SEL else Color.TRANSPARENT, 1.04f); setPadding(px(24), 0, px(24), 0)
                    addView(txt(name, 20, if (on) N.TEXT else N.MUTED, 500, tag = if (on) "p" else "s"))
                    setOnClickListener { 
                        if (selectedCategoryName != name) { selectedCategoryName = name; refresh() }
                    }
                }
                catRow.addView(tab, LinearLayout.LayoutParams(-2, -1).apply { if (index > 0) marginStart = px(12) })
            }
        } else {
            for (i in 0 until catsList.size) {
                val name = catsList[i]
                val on = name == selectedCategoryName
                val tab = catRow.getChildAt(i) as LinearLayout
                val tv = tab.getChildAt(0) as TextView
                tab.background = rr(if (on) N.SEL else Color.TRANSPARENT, px(26))
                tv.setTextColor(if (on) N.TEXT else N.MUTED)
                tv.tag = if (on) "p" else "s"
            }
        }
        
        // 4. Filter the channels
        var list = allFavs
        if (selectedCategoryName != "All") {
            list = list.filter { ch ->
                val chCatName = if (ch.id > 0) {
                    if (ch.cat in GENRES) GENRES[ch.cat]!! else "Other"
                } else {
                    val name = Free.catName(ch.lang)
                    if (name == "Free" || name.isBlank()) "Other" else name
                }
                chCatName == selectedCategoryName
            }
        }

        if (sortAlpha) list = list.sortedBy { it.name.lowercase() }
        sortLabel.text = if (sortAlpha) "A to Z" else "Channel order"
        count.text = "${list.size} channel${if (list.size == 1) "" else "s"}"
        
        // Prevent complete grid wipe if contents are exactly the same
        val old = adapter.items
        if (old != list) {
            if (old.size == list.size && old == list) {
                // Same items, skip wipe
            } else {
                adapter.submit(list)
            }
        }
        
        content.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        empty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }
}
