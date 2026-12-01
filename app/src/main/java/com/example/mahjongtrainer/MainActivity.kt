package com.example.mahjongtrainer

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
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

    private lateinit var handRow: FlowLayout
    private lateinit var infoView: TextView
    private lateinit var summaryBox: LinearLayout
    private lateinit var resultContainer: LinearLayout
    private val meldButtons = ArrayList<MaterialButton>()
    private val keypadTiles = HashMap<Int, ImageView>()

    private var keyWidth = 0
    private var handWidth = 0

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

    // ---------------------------------------------------------------- 画面の組み立て

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildUi(): View {
        val screenWidth = resources.displayMetrics.widthPixels
        // 牌9枚が1行に収まる幅
        keyWidth = (screenWidth - dp(26) - dp(3) * 8) / 9
        // 手牌14枚が1行に収まる幅
        handWidth = (screenWidth - dp(26) - dp(2) * 13) / 14

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(28))
        }

        root.addView(label("手牌"))
        handRow = FlowLayout(this).apply { gap = dp(2) }
        root.addView(handRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        infoView = TextView(this).apply {
            textSize = 12f
            alpha = 0.65f
            setPadding(0, dp(6), 0, dp(2))
        }
        root.addView(infoView)

        root.addView(label("牌をタップして入力（手牌の牌をタップすると取り消し）"))
        root.addView(keypadRow(0, 9))
        root.addView(keypadRow(9, 9))
        root.addView(keypadRow(18, 9))
        root.addView(keypadRow(27, 7))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        controls.addView(wideButton("1枚戻す") { undo() })
        controls.addView(wideButton("クリア") { clearHand() })
        controls.addView(wideButton("ランダム") { randomHand() })
        root.addView(controls)

        root.addView(label("鳴いた面子の数"))
        val meldRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (m in 0..4) {
            val button = MaterialButton(this).apply {
                text = m.toString()
                textSize = 15f
                insetTop = 0
                insetBottom = 0
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(3) }
                setOnClickListener { setMelds(m) }
            }
            meldButtons.add(button)
            meldRow.addView(button)
        }
        root.addView(meldRow)
        updateMeldButtons()

        root.addView(CheckBox(this).apply {
            text = "二段先の受け入れも計算する（同じ枚数の候補を比べるとき）"
            textSize = 12f
            setPadding(0, dp(8), 0, dp(2))
            setOnCheckedChangeListener { _, checked ->
                deep = checked
                refresh()
            }
        })

        summaryBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(6))
        }
        root.addView(summaryBox)

        resultContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(resultContainer)

        return ScrollView(this).apply {
            isFillViewport = true
            addView(root, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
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

    /** 牌1枚の画像ビュー。幅を指定すると縦横比 3:4 で高さが決まる。 */
    private fun tileImage(tile: Int, width: Int, onClick: (() -> Unit)? = null): ImageView =
        ImageView(this).apply {
            setImageDrawable(TileDrawable(tile))
            layoutParams = ViewGroup.LayoutParams(width, width * 4 / 3)
            contentDescription = Tiles.name(tile)
            if (onClick != null) {
                isClickable = true
                setOnClickListener { onClick() }
                setOnTouchListener { v, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> v.alpha = 0.55f
                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL -> v.alpha = 1f
                    }
                    false
                }
            }
        }

    private fun keypadRow(start: Int, n: Int): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(3))
        }
        for (i in start until start + n) {
            val view = tileImage(i, keyWidth) { addTile(i) }
            view.layoutParams = LinearLayout.LayoutParams(keyWidth, keyWidth * 4 / 3)
                .apply { marginEnd = dp(3) }
            keypadTiles[i] = view
            row.addView(view)
        }
        return row
    }

    // ---------------------------------------------------------------- 手牌の操作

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

    private fun removeTile(i: Int) {
        if (counts[i] <= 0) return
        counts[i]--
        val at = history.lastIndexOf(i)
        if (at >= 0) history.removeAt(at)
        refresh()
    }

    private fun undo() {
        if (history.isEmpty()) return
        counts[history.removeAt(history.size - 1)]--
        refresh()
    }

    private fun clearHand() {
        counts.fill(0)
        history.clear()
        refresh()
    }

    private fun randomHand() {
        if (melds != 0) {
            toast("ランダム手牌は鳴き0のときだけ使えます")
            return
        }
        clearHand()
        val drawn = Analyzer.randomHand()
        for (t in 0 until Tiles.COUNT) {
            repeat(drawn[t]) {
                counts[t]++
                history.add(t)
            }
        }
        refresh()
    }

    private fun setMelds(m: Int) {
        melds = m
        val max = Analyzer.handSizeWithDraw(melds)
        while (Tiles.total(counts) > max && history.isNotEmpty()) {
            counts[history.removeAt(history.size - 1)]--
        }
        updateMeldButtons()
        refresh()
    }

    private fun updateMeldButtons() {
        meldButtons.forEachIndexed { i, b -> b.alpha = if (i == melds) 1f else 0.4f }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    // ---------------------------------------------------------------- 表示の更新

    private fun refresh() {
        val total = Tiles.total(counts)
        val withDraw = Analyzer.handSizeWithDraw(melds)
        val noDraw = Analyzer.handSizeNoDraw(melds)

        // 手牌
        handRow.removeAllViews()
        for (t in 0 until Tiles.COUNT) {
            repeat(counts[t]) {
                handRow.addView(tileImage(t, handWidth) { removeTile(t) })
            }
        }

        // 使い切った牌は薄く
        val full = total >= withDraw
        for ((t, view) in keypadTiles) {
            view.alpha = if (counts[t] >= 4 || full) 0.3f else 1f
        }

        infoView.text = "手牌 ${total}枚 / 鳴き ${melds}面子" +
                (if (melds > 0) "（七対子・国士は対象外）" else "")

        if (total != withDraw && total != noDraw) {
            setSummary("ツモ番なら${withDraw}枚、打牌後の形を見るなら${noDraw}枚を入力してください。")
            resultContainer.removeAllViews()
            return
        }

        val snapshot = counts.copyOf()
        val meldsNow = melds
        val deepNow = deep
        val gen = generation.incrementAndGet()
        setSummary("計算中…")
        resultContainer.removeAllViews()

        worker.execute {
            try {
                if (total == withDraw) {
                    val won = Shanten.of(snapshot, meldsNow) == -1
                    val options = if (won) emptyList() else Analyzer.analyze(snapshot, meldsNow, deepNow)
                    main.post { if (gen == generation.get()) renderDiscards(won, options) }
                } else {
                    val state = Analyzer.evaluate(snapshot, meldsNow)
                    main.post { if (gen == generation.get()) renderHandState(state) }
                }
            } catch (t: Throwable) {
                main.post {
                    if (gen == generation.get()) setSummary("計算に失敗しました: ${t.message}")
                }
            }
        }
    }

    private fun setSummary(text: String) {
        summaryBox.removeAllViews()
        summaryBox.addView(TextView(this).apply {
            this.text = text
            textSize = 14f
        })
    }

    private fun renderHandState(state: HandState) {
        summaryBox.removeAllViews()
        summaryBox.addView(TextView(this).apply {
            text = "この形: ${shantenLabel(state.shanten)}" +
                    if (state.shanten >= 0) " / 受け入れ ${state.ukeire}枚" else ""
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        resultContainer.removeAllViews()
        if (state.tiles.isNotEmpty()) {
            resultContainer.addView(label("受け入れ牌"))
            resultContainer.addView(acceptanceFlow(state.tiles))
        }
    }

    private fun renderDiscards(won: Boolean, options: List<DiscardOption>) {
        resultContainer.removeAllViews()
        if (won) {
            setSummary("和了形です（役の有無・点数は判定していません）")
            return
        }
        if (options.isEmpty()) {
            setSummary("候補がありません。")
            return
        }

        val best = options.first()
        summaryBox.removeAllViews()
        summaryBox.addView(TextView(this).apply {
            text = "最善の打牌 "
            textSize = 15f
        })
        summaryBox.addView(tileImage(best.discard, dp(32)))
        summaryBox.addView(TextView(this).apply {
            text = "  ${shantenLabel(best.shanten)} / 受け入れ ${best.ukeire}枚"
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(dp(4), 0, 0, 0)
        })

        resultContainer.addView(label("打牌候補（良い順）"))
        for (option in options) {
            resultContainer.addView(discardRow(option, isBest = isTiedWithBest(option, best)))
        }
        resultContainer.addView(TextView(this).apply {
            text = "※ 受け入れ枚数は自分の手牌だけを引いた残り枚数です。" +
                    "他家の捨て牌やドラ・役・リスクは考慮していません。"
            textSize = 11f
            alpha = 0.6f
            setPadding(0, dp(12), 0, 0)
        })
    }

    private fun isTiedWithBest(option: DiscardOption, best: DiscardOption): Boolean =
        option.shanten == best.shanten && option.ukeire == best.ukeire

    private fun discardRow(option: DiscardOption, isBest: Boolean): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            if (isBest) {
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.argb(34, 76, 175, 80))
                }
            }
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(this).apply {
            text = if (isBest) "◎ 打 " else "・打 "
            textSize = 14f
        })
        head.addView(tileImage(option.discard, dp(28)))

        val detail = StringBuilder("  ").append(shantenLabel(option.shanten))
        if (option.shanten >= 0) {
            detail.append(" / ").append(option.ukeire).append("枚")
            if (option.deepUkeire >= 0) detail.append(" / 二段先 ").append(option.deepUkeire)
        }
        head.addView(TextView(this).apply {
            text = detail.toString()
            textSize = 14f
            if (isBest) setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        row.addView(head)

        if (option.shanten >= 0 && option.tiles.isNotEmpty()) {
            row.addView(acceptanceFlow(option.tiles))
        }
        return row
    }

    /** 受け入れ牌を「牌 ×枚数」のまとまりで折り返し表示する。 */
    private fun acceptanceFlow(tiles: List<Acceptance>): FlowLayout {
        val flow = FlowLayout(this).apply {
            gap = dp(6)
            setPadding(0, dp(6), 0, 0)
        }
        for (acceptance in tiles) {
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            chip.addView(tileImage(acceptance.tile, dp(20)))
            chip.addView(TextView(this).apply {
                text = "×${acceptance.remaining}"
                textSize = 11f
                alpha = 0.75f
                setPadding(dp(2), 0, 0, 0)
            })
            flow.addView(chip)
        }
        return flow
    }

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
