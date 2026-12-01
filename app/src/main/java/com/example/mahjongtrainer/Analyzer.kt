package com.example.mahjongtrainer

/** 受け入れ牌1種 */
data class Acceptance(val tile: Int, val remaining: Int)

/** 打牌候補1つの評価結果 */
data class DiscardOption(
    val discard: Int,
    val shanten: Int,
    val ukeire: Int,
    val tiles: List<Acceptance>,
    /** 二段先の受け入れ合計（計算していない場合は -1） */
    val deepUkeire: Int = -1
)

/** 13枚形（打牌後）の評価結果 */
data class HandState(
    val shanten: Int,
    val ukeire: Int,
    val tiles: List<Acceptance>
)

object Analyzer {

    /** ツモ番（打牌前）の手牌枚数。鳴き1つにつき3枚減る。 */
    fun handSizeWithDraw(melds: Int): Int = 14 - 3 * melds

    /** 打牌後の手牌枚数。 */
    fun handSizeNoDraw(melds: Int): Int = 13 - 3 * melds

    /**
     * 打牌後（13枚形）のシャンテン数と受け入れ（有効牌）を求める。
     * 残り枚数は自分の手牌だけを引いた枚数で、他家の捨て牌は考慮しない。
     */
    fun evaluate(counts: IntArray, melds: Int): HandState = Ctx(melds).evaluate(counts.copyOf())

    /**
     * ツモ番の手牌から全ての打牌候補を評価し、良い順に並べて返す。
     *
     * 並び順: シャンテン数が小さい > 受け入れが広い > 二段先の受け入れが広い > 牌の順。
     *
     * @param deep true なら「最小シャンテン数で並んだ候補」に限り二段先の受け入れも計算する。
     *             全候補で計算すると重くなるうえ、比較に意味があるのは同じシャンテン数の中だけ。
     */
    fun analyze(counts: IntArray, melds: Int, deep: Boolean = false): List<DiscardOption> {
        val ctx = Ctx(melds)
        val work = counts.copyOf()
        val base = ArrayList<DiscardOption>()

        for (d in 0 until Tiles.COUNT) {
            if (work[d] == 0) continue
            work[d]--
            val state = ctx.evaluate(work)
            base.add(DiscardOption(d, state.shanten, state.ukeire, state.tiles))
            work[d]++
        }
        if (base.isEmpty()) return emptyList()

        var options: List<DiscardOption> = base
        if (deep) {
            val bestShanten = base.minOf { it.shanten }
            options = base.map { o ->
                if (o.shanten != bestShanten || o.shanten < 0) {
                    o
                } else {
                    work[o.discard]--
                    val value = ctx.deepUkeire(work, o.tiles)
                    work[o.discard]++
                    o.copy(deepUkeire = value)
                }
            }
        }

        return options.sortedWith(
            compareBy<DiscardOption> { it.shanten }
                .thenByDescending { it.ukeire }
                .thenByDescending { it.deepUkeire }
                .thenBy { it.discard }
        )
    }

    /** 練習用のランダム手牌（14枚）。 */
    fun randomHand(random: java.util.Random = java.util.Random()): IntArray {
        val wall = IntArray(136) { it / 4 }
        for (i in wall.indices.reversed()) {
            val j = random.nextInt(i + 1)
            val tmp = wall[i]; wall[i] = wall[j]; wall[j] = tmp
        }
        val counts = IntArray(Tiles.COUNT)
        for (i in 0 until 14) counts[wall[i]]++
        return counts
    }

    /**
     * 1回の解析の間だけ生きるシャンテン数キャッシュ付きの計算コンテキスト。
     * 同じ形が何度も現れるので、キャッシュで二段先の計算が10倍以上速くなる。
     */
    private class Ctx(val melds: Int) {

        private data class Key(val a: Long, val b: Long)

        private val cache = HashMap<Key, Int>()

        private fun key(c: IntArray): Key {
            var a = 0L
            var b = 0L
            for (i in 0 until 21) a = a or (c[i].toLong() shl (i * 3))
            for (i in 21 until Tiles.COUNT) b = b or (c[i].toLong() shl ((i - 21) * 3))
            return Key(a, b)
        }

        fun shanten(c: IntArray): Int {
            val k = key(c)
            val hit = cache[k]
            if (hit != null) return hit
            val v = Shanten.of(c, melds)
            if (cache.size < MAX_CACHE) cache[k] = v
            return v
        }

        fun evaluate(counts: IntArray): HandState {
            val current = shanten(counts)
            val list = ArrayList<Acceptance>()
            var total = 0
            for (t in 0 until Tiles.COUNT) {
                if (counts[t] >= 4) continue
                counts[t]++
                val s = shanten(counts)
                counts[t]--
                if (s < current) {
                    val remaining = 4 - counts[t]
                    list.add(Acceptance(t, remaining))
                    total += remaining
                }
            }
            return HandState(current, total, list)
        }

        /**
         * 二段先の受け入れ: 有効牌を1枚引いたあと最良の打牌をしたときの受け入れ枚数を、
         * その牌の残り枚数で重み付けして合計したもの。広いほど手が伸びやすい。
         */
        fun deepUkeire(hand13: IntArray, acceptance: List<Acceptance>): Int {
            var total = 0
            for ((tile, remaining) in acceptance) {
                hand13[tile]++
                var bestUkeire = 0
                var bestShanten = Int.MAX_VALUE
                for (d in 0 until Tiles.COUNT) {
                    if (hand13[d] == 0) continue
                    hand13[d]--
                    val next = evaluate(hand13)
                    hand13[d]++
                    if (next.shanten < bestShanten ||
                        (next.shanten == bestShanten && next.ukeire > bestUkeire)
                    ) {
                        bestShanten = next.shanten
                        bestUkeire = next.ukeire
                    }
                }
                hand13[tile]--
                total += remaining * bestUkeire
            }
            return total
        }

        companion object {
            private const val MAX_CACHE = 300_000
        }
    }
}
