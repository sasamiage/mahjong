package com.example.mahjongtrainer

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : AppCompatActivity() {

    private val counts = IntArray(Tiles.COUNT)
    private val history = ArrayList<Int>()
    private var melds = 0
    private var deep = false

    private lateinit var handView: TextView
    private lateinit var infoView: TextView
    private lateinit var resultView: TextView
    private val meldButtons = ArrayList<MaterialButton>()

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val generation = AtomicInteger(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        refresh()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- UI

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(24))
        }

        handView = TextView(this).apply {
            textSize = 26f
            setPadding(0, dp(4), 0, dp(2))
        }
        infoView = TextView(this).apply {
            textSize = 13f
            alpha = 0.7f
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(handView)
        root.addView(infoView)

        // 牌キーパッド
        root.addView(label("牌をタップして手牌を入力"))
        root.addView(keypadRow(0, 9))    // 萬子
        root.addView(keypadRow(9, 9))    // 筒子
        root.addView(keypadRow(18, 9))   // 索子
        root.addView(keypadRow(27, 7))   // 字牌

        // 操作ボタン
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        controls.addView(wideButton("1枚戻す") {
            if (history.isNotEmpty()) {
                counts[history.removeAt(history.size - 1)]--
                refresh()
            }
        })
        controls.addView(wideButton("クリア") {
            counts.fill(0)
            history.clear()
            refresh()
        })
        controls.addView(wideButton("ランダム") {
            counts.fill(0)
            history.clear()
            if (melds == 0) {
                val r = Analyzer.randomHand()
                for (t in 0 until Tiles.COUNT) {
                    repeat(r[t]) { counts[t]++; history.add(t) }
                }
            } else {
                toast("ランダム手牌は鳴き0のときだけ使えます")
            }
            refresh()
        })
        root.addView(controls)

        // 鳴き数
        root.addView(label("鳴いた面子の数"))
        val meldRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (m in 0..4) {
            val b = MaterialButton(this).apply {
                text = m.toString()
                textSize = 15f
                insetTop = 0
                insetBottom = 0
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    marginEnd = dp(3)
                }
                setOnClickListener {
                    melds = m
                    val max = Analyzer.handSizeWithDraw(melds)
                    while (Tiles.total(counts) > max && history.isNotEmpty()) {
                        counts[history.removeAt(history.size - 1)]--
                    }
                    updateMeldButtons()
                    refresh()
                }
            }
            meldButtons.add(b)
            meldRow.addView(b)
        }
        root.addView(meldRow)
        updateMeldButtons()

        val check = CheckBox(this).apply {
            text = "二段先の受け入れも計算する（同枚数の候補を比べるとき有効・やや重い）"
            textSize = 13f
            setPadding(0, dp(10), 0, dp(4))
            setOnCheckedChangeListener { _, checked -> deep = checked; refresh() }
        }
        root.addView(check)

        resultView = TextView(this).apply {
            textSize = 15f
            setPadding(0, dp(10), 0, 0)
            setTextIsSelectable(true)
        }
        root.addView(resultView)

        return ScrollView(this).apply {
            addView(root, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
    }

    private fun label(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 12f
        alpha = 0.6f
        setPadding(0, dp(10), 0, dp(4))
    }

    private fun wideButton(text: String, onClick: () -> Unit): MaterialButton =
        MaterialButton(this).apply {
            this.text = text
            textSize = 13f
            insetTop = 0
            insetBottom = 0
            layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(4) }
            setOnClickListener { onClick() }
        }

    private fun keypadRow(start: Int, n: Int): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        for (i in start until start + n) {
            val b = MaterialButton(this).apply {
                text = Tiles.name(i)
                textSize = 13f
                insetTop = 0
                insetBottom = 0
                minWidth = 0
                minimumWidth = 0
                setPadding(0, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(2) }
                setOnClickListener { addTile(i) }
            }
            row.addView(b)
        }
        // 9列に揃えるための余白
        repeat(9 - n) {
            row.addView(View(this), LinearLayout.LayoutParams(0, dp(42), 1f))
        }
        return row
    }

    private fun updateMeldButtons() {
        meldButtons.forEachIndexed { i, b -> b.alpha = if (i == melds) 1f else 0.4f }
    }

    private fun addTile(i: Int) {
        if (counts[i] >= 4) {
            toast("${Tiles.name(i)} は4枚までです")
            return
        }
        val max = Analyzer.handSizeWithDraw(melds)
        if (Tiles.total(counts) >= max) {
            toast("この鳴き数では${max}枚までです")
            return
        }
        counts[i]++
        history.add(i)
        refresh()
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    // ---------------------------------------------------------------- 計算

    private fun refresh() {
        val total = Tiles.total(counts)
        val withDraw = Analyzer.handSizeWithDraw(melds)
        val noDraw = Analyzer.handSizeNoDraw(melds)

        handView.text = if (total == 0) "（手牌なし）" else Tiles.format(counts)
        infoView.text = "手牌 ${total}枚 / 鳴き ${melds}面子" +
                (if (melds > 0) "（七対子・国士は対象外）" else "")

        if (total != withDraw && total != noDraw) {
            resultView.text = "ツモ番なら${withDraw}枚、打牌後の形を見るなら${noDraw}枚を入力してください。"
            return
        }

        val snapshot = counts.copyOf()
        val meldsNow = melds
        val deepNow = deep
        val gen = generation.incrementAndGet()
        resultView.text = "計算中…"

        worker.execute {
            val text = try {
                if (total == withDraw) formatDiscards(snapshot, meldsNow, deepNow)
                else formatHandState(snapshot, meldsNow)
            } catch (t: Throwable) {
                "計算に失敗しました: ${t.message}"
            }
            main.post {
                if (gen == generation.get()) resultView.text = text
            }
        }
    }

    private fun formatHandState(hand: IntArray, melds: Int): String {
        val state = Analyzer.evaluate(hand, melds)
        val sb = StringBuilder()
        sb.append("この形: ").append(shantenLabel(state.shanten)).append('\n')
        if (state.shanten >= 0) {
            sb.append("受け入れ ").append(state.ukeire).append("枚\n")
            sb.append(acceptanceLine(state.tiles))
        }
        return sb.toString()
    }

    private fun formatDiscards(hand: IntArray, melds: Int, deep: Boolean): String {
        if (Shanten.of(hand, melds) == -1) {
            return "和了形です（${Tiles.format(hand)}）\n※ 役の有無・点数は判定していません。"
        }
        val options = Analyzer.analyze(hand, melds, deep)
        if (options.isEmpty()) return "候補がありません。"

        val bestShanten = options.first().shanten
        val bestUkeire = options.first().ukeire
        val sb = StringBuilder()
        sb.append("■ 最善の打牌: ").append(Tiles.name(options.first().discard))
        sb.append("  → ").append(shantenLabel(bestShanten))
        sb.append(" / 受け入れ ").append(bestUkeire).append("枚\n\n")
        sb.append("打牌候補（良い順）\n")

        options.forEachIndexed { index, o ->
            val mark = if (o.shanten == bestShanten && o.ukeire == bestUkeire) "◎" else "・"
            sb.append(mark)
            sb.append(" 打 ").append(Tiles.name(o.discard)).append("  ")
            sb.append(shantenLabel(o.shanten))
            if (o.shanten >= 0) {
                sb.append(" / ").append(o.ukeire).append("枚")
                if (o.deepUkeire >= 0) sb.append(" / 二段先 ").append(o.deepUkeire)
            }
            sb.append('\n')
            if (o.shanten >= 0 && o.tiles.isNotEmpty()) {
                sb.append("    ").append(acceptanceLine(o.tiles)).append('\n')
            }
            if (index < options.size - 1) sb.append('\n')
        }
        sb.append("\n※ 受け入れ枚数は自分の手牌だけを引いた残り枚数です。")
        sb.append("他家の捨て牌やドラ・役・リスクは考慮していません。")
        return sb.toString()
    }

    private fun acceptanceLine(tiles: List<Acceptance>): String =
        tiles.joinToString(" ") { "${Tiles.name(it.tile)}(${it.remaining})" }

    private fun shantenLabel(s: Int): String = when (s) {
        -1 -> "和了"
        0 -> "テンパイ"
        1 -> "一向聴"
        2 -> "二向聴"
        3 -> "三向聴"
        4 -> "四向聴"
        5 -> "五向聴"
        6 -> "六向聴"
        7 -> "七向聴"
        else -> "${s}向聴"
    }
}
