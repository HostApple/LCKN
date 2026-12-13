package com.example.ui.components

internal class SpringNode(
    var x: Float,
    var k: Float = 400f,
    var c: Float = 30f,
    var t: Float = x,
    var v: Float = 0f
) {
    fun tune(stiffness: Float, damping: Float) {
        k = stiffness
        c = damping
    }

    fun step(dt: Float) {
        val a = -k * (x - t) - c * v
        v += a * dt
        x += v * dt
    }

    fun isSettled(epsilonPos: Float = 0.02f, epsilonVel: Float = 0.08f): Boolean {
        return kotlin.math.abs(x - t) < epsilonPos && kotlin.math.abs(v) < epsilonVel
    }
}

internal fun rubberDamp(x: Float, min: Float, max: Float, limit: Float): Float {
    return when {
        x < min -> min - (1f - 1f / ((min - x) * 0.55f / limit + 1f)) * limit
        x > max -> max + (1f - 1f / ((x - max) * 0.55f / limit + 1f)) * limit
        else -> x
    }
}
