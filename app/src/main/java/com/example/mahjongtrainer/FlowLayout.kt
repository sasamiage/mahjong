package com.example.mahjongtrainer

import android.content.Context
import android.view.View
import android.view.ViewGroup
import kotlin.math.max

/**
 * 子ビューを横に並べ、幅が足りなくなったら次の行に折り返すだけの単純なレイアウト。
 * 手牌や受け入れ牌を並べるのに使う。
 */
class FlowLayout(context: Context) : ViewGroup(context) {

    /** 牌と牌の間隔（px） */
    var gap: Int = 0

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val usable = width - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var rowHeight = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            measureChild(
                child,
                MeasureSpec.makeMeasureSpec(usable, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )
            if (x > 0 && x + child.measuredWidth > usable) {
                x = 0
                y += rowHeight + gap
                rowHeight = 0
            }
            x += child.measuredWidth + gap
            rowHeight = max(rowHeight, child.measuredHeight)
        }

        setMeasuredDimension(width, paddingTop + paddingBottom + y + rowHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val usable = (r - l) - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var rowHeight = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            if (x > 0 && x + child.measuredWidth > usable) {
                x = 0
                y += rowHeight + gap
                rowHeight = 0
            }
            child.layout(
                paddingLeft + x,
                paddingTop + y,
                paddingLeft + x + child.measuredWidth,
                paddingTop + y + child.measuredHeight
            )
            x += child.measuredWidth + gap
            rowHeight = max(rowHeight, child.measuredHeight)
        }
    }
}
