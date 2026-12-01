package com.example.mahjongtrainer

/**
 * 牌のインデックス定義。
 *  0..8  : 1m..9m (萬子)
 *  9..17 : 1p..9p (筒子)
 * 18..26 : 1s..9s (索子)
 * 27..33 : 東 南 西 北 白 發 中
 */
object Tiles {
    const val COUNT = 34

    val NAMES: List<String> = buildList {
        for (n in 1..9) add("${n}m")
        for (n in 1..9) add("${n}p")
        for (n in 1..9) add("${n}s")
        addAll(listOf("東", "南", "西", "北", "白", "發", "中"))
    }

    /** 么九牌（国士無双用） */
    val TERMINALS_AND_HONORS = intArrayOf(0, 8, 9, 17, 18, 26, 27, 28, 29, 30, 31, 32, 33)

    fun isSuited(i: Int): Boolean = i < 27

    /** 数牌の中での数字 - 1 (0..8)。字牌では意味を持たない。 */
    fun rank(i: Int): Int = i % 9

    fun name(i: Int): String = NAMES[i]

    /**
     * 手牌を画面表示用の文字列にする（例: "123m 456p 東東"）。
     * 字牌を漢字で出すので [parse] では読み戻せない。表示専用。
     */
    fun format(counts: IntArray): String {
        val sb = StringBuilder()
        for (suit in 0..2) {
            val part = StringBuilder()
            for (n in 0..8) {
                val idx = suit * 9 + n
                repeat(counts[idx]) { part.append(n + 1) }
            }
            if (part.isNotEmpty()) {
                sb.append(part).append(when (suit) { 0 -> "m"; 1 -> "p"; else -> "s" }).append(' ')
            }
        }
        for (i in 27 until COUNT) {
            repeat(counts[i]) { sb.append(NAMES[i]) }
        }
        return sb.toString().trim()
    }

    /** "123m456p78s11z" 形式の文字列を読み込む（テスト・共有用）。 */
    fun parse(text: String): IntArray {
        val counts = IntArray(COUNT)
        val pending = ArrayList<Int>()
        for (ch in text) {
            when {
                ch.isDigit() -> pending.add(ch - '0')
                else -> {
                    val base = when (ch) {
                        'm' -> 0
                        'p' -> 9
                        's' -> 18
                        'z' -> 27
                        else -> continue
                    }
                    for (n in pending) {
                        val idx = base + n - 1
                        if (idx in 0 until COUNT) counts[idx]++
                    }
                    pending.clear()
                }
            }
        }
        return counts
    }

    fun total(counts: IntArray): Int = counts.sum()
}
