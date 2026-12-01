package com.example.mahjongtrainer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class ShantenTest {

    /** 手牌表記のミスで期待値がずれないように、必ず枚数も確認する。 */
    private fun check(hand: String, tiles: Int, expectedShanten: Int) {
        val counts = Tiles.parse(hand)
        assertEquals("$hand の枚数", tiles, Tiles.total(counts))
        assertEquals("$hand のシャンテン数", expectedShanten, Shanten.of(counts))
    }

    @Test
    fun completedHands() {
        check("123m456m789m123p11z", 14, -1)   // 一般形
        check("11223344556677m", 14, -1)       // 七対子
        check("19m19p19s12345677z", 14, -1)    // 国士無双
        check("111222333444m55p", 14, -1)      // 四暗刻形
    }

    @Test
    fun tenpaiHands() {
        check("123m456m789m123p1z", 13, 0)     // 単騎待ち
        check("1112345678999m", 13, 0)         // 九蓮宝燈（13面待ち）
        check("19m19p19s1234567z", 13, 0)      // 国士13面
        check("1133557799m112p", 13, 0)        // 七対子テンパイ
        check("123m456m789m12p99s", 13, 0)     // 両面待ち
    }

    @Test
    fun farHands() {
        // 13種バラバラ = 七対子六向聴
        check("258m369p147s1234z", 13, 6)
        // 一般形だけなら8向聴
        assertEquals(8, Shanten.standard(Tiles.parse("258m369p147s1234z"), 0))
    }

    @Test
    fun openHands() {
        // 1鳴き → 門前部分は10枚。2面子 + 両面 + 雀頭 でテンパイ。
        val one = Tiles.parse("123m456m78m11z")
        assertEquals(10, Tiles.total(one))
        assertEquals(0, Shanten.standard(one, 1))

        // 2鳴き → 門前部分は7枚。1面子 + 両面 + 雀頭 でテンパイ。
        val two = Tiles.parse("123m45m11z")
        assertEquals(7, Tiles.total(two))
        assertEquals(0, Shanten.standard(two, 2))

        // 3鳴き → 門前部分は4枚。雀頭 + 両面 でテンパイ。
        val three = Tiles.parse("45m11z")
        assertEquals(4, Tiles.total(three))
        assertEquals(0, Shanten.standard(three, 3))

        // 1鳴き + 3面子 + 単騎 → テンパイ
        val tanki = Tiles.parse("123m456m789m1z")
        assertEquals(10, Tiles.total(tanki))
        assertEquals(0, Shanten.standard(tanki, 1))

        // 1鳴き + 2面子 + 両面 + 両面（雀頭がない）→ 一向聴
        val noHead = Tiles.parse("123m456m78m12p")
        assertEquals(10, Tiles.total(noHead))
        assertEquals(1, Shanten.standard(noHead, 1))
    }

    @Test
    fun shantenNeverBelowMinusOne() {
        val rnd = Random(1)
        repeat(2000) {
            val hand = Analyzer.randomHand(rnd)
            val s = Shanten.of(hand)
            assertTrue("shanten out of range: $s", s in -1..8)
        }
    }

    /**
     * 帰納的整合性: テンパイでない手は、必ず「1枚入れ替えてシャンテン数が1減る」形が存在し、
     * かつそれ以上は減らない。これが全ての手で成り立てば、値は真の交換距離と一致する。
     */
    @Test
    fun bellmanConsistency() {
        val rnd = Random(42)
        repeat(300) {
            val hand = Analyzer.randomHand(rnd)
            // 13枚にする
            for (t in 0 until Tiles.COUNT) {
                if (hand[t] > 0) { hand[t]--; break }
            }
            val s = Shanten.of(hand)
            if (s <= 0) return@repeat
            var bestNext = Int.MAX_VALUE
            for (a in 0 until Tiles.COUNT) {
                if (hand[a] == 0) continue
                hand[a]--
                for (b in 0 until Tiles.COUNT) {
                    if (hand[b] >= 4) continue
                    hand[b]++
                    bestNext = minOf(bestNext, Shanten.of(hand))
                    hand[b]--
                }
                hand[a]++
            }
            assertEquals("shanten should be 1 + best reachable", s, bestNext + 1)
        }
    }

    @Test
    fun ukeireOfTenpaiHand() {
        // 123m456m789m123p1z は 1z 単騎 → 受け入れは 1z の残り3枚
        val state = Analyzer.evaluate(Tiles.parse("123m456m789m123p1z"), 0)
        assertEquals(0, state.shanten)
        assertEquals(3, state.ukeire)
        assertEquals(1, state.tiles.size)
        assertEquals(27, state.tiles[0].tile)
    }

    @Test
    fun discardRankingPrefersWiderAcceptance() {
        // 123m456m789m12p99s + 1z : 1z を切るのが最善（他は受け入れを壊す）
        val hand = Tiles.parse("123m456m789m12p99s1z")
        assertEquals(14, Tiles.total(hand))
        val options = Analyzer.analyze(hand, 0, deep = false)
        assertEquals(27, options.first().discard)   // 東を切る
        assertEquals(0, options.first().shanten)    // テンパイになる
    }
}
