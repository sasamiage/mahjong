package com.example.mahjongtrainer

/**
 * シャンテン数計算。
 *
 * 戻り値: -1 = 和了形, 0 = テンパイ, 1 = 一向聴, 2 = 二向聴 ...
 *
 * 一般形は「4面子1雀頭」への距離を
 *     シャンテン数 = 8 - 2*(面子数) - (部分形の数) - (雀頭があれば 1)
 * として、面子数 + 部分形の数 <= 4 の制約下で全分解を探索して最小値を取る。
 * 鳴いた面子は melds として面子数に加算する。
 */
object Shanten {

    /** 一般形・七対子・国士を含めた最小シャンテン数。 */
    fun of(counts: IntArray, melds: Int = 0): Int {
        var best = standard(counts, melds)
        if (melds == 0) {
            best = minOf(best, chiitoitsu(counts), kokushi(counts))
        }
        return best
    }

    /** 一般形（4面子1雀頭）のシャンテン数。 */
    fun standard(counts: IntArray, melds: Int): Int {
        val c = counts.copyOf()
        var best = 8

        fun rec(i: Int, sets: Int, partials: Int, head: Boolean) {
            if (sets + partials > 4) return
            if (i > 33) {
                val v = 8 - 2 * sets - partials - if (head) 1 else 0
                if (v < best) best = v
                return
            }
            if (c[i] == 0) {
                rec(i + 1, sets, partials, head)
                return
            }
            val suited = Tiles.isSuited(i)
            val rank = Tiles.rank(i)
            val canAddBlock = sets + partials < 4

            // 暗刻
            if (c[i] >= 3 && canAddBlock) {
                c[i] -= 3; rec(i, sets + 1, partials, head); c[i] += 3
            }
            // 順子
            if (suited && rank <= 6 && c[i + 1] > 0 && c[i + 2] > 0 && canAddBlock) {
                c[i]--; c[i + 1]--; c[i + 2]--
                rec(i, sets + 1, partials, head)
                c[i]++; c[i + 1]++; c[i + 2]++
            }
            // 対子を雀頭にする
            if (c[i] >= 2 && !head) {
                c[i] -= 2; rec(i, sets, partials, true); c[i] += 2
            }
            // 対子を面子候補にする
            if (c[i] >= 2 && canAddBlock) {
                c[i] -= 2; rec(i, sets, partials + 1, head); c[i] += 2
            }
            // 両面・辺張
            if (suited && rank <= 7 && c[i + 1] > 0 && canAddBlock) {
                c[i]--; c[i + 1]--
                rec(i, sets, partials + 1, head)
                c[i]++; c[i + 1]++
            }
            // 嵌張
            if (suited && rank <= 6 && c[i + 2] > 0 && canAddBlock) {
                c[i]--; c[i + 2]--
                rec(i, sets, partials + 1, head)
                c[i]++; c[i + 2]++
            }
            // 浮き牌として捨てる
            c[i]--; rec(i, sets, partials, head); c[i]++
        }

        rec(0, melds, 0, false)
        return best
    }

    /** 七対子のシャンテン数（門前のみ）。 */
    fun chiitoitsu(counts: IntArray): Int {
        var pairs = 0
        var kinds = 0
        for (x in counts) {
            if (x >= 2) pairs++
            if (x >= 1) kinds++
        }
        var s = 6 - pairs
        if (kinds < 7) s += 7 - kinds   // 種類が足りない分は必ず引き直しが必要
        return s
    }

    /** 国士無双のシャンテン数（門前のみ）。 */
    fun kokushi(counts: IntArray): Int {
        var kinds = 0
        var hasPair = false
        for (i in Tiles.TERMINALS_AND_HONORS) {
            if (counts[i] >= 1) kinds++
            if (counts[i] >= 2) hasPair = true
        }
        return 13 - kinds - if (hasPair) 1 else 0
    }

    /** 和了形かどうか（14枚、または鳴きを含めた形）。 */
    fun isWinningHand(counts: IntArray, melds: Int = 0): Boolean = of(counts, melds) == -1
}
