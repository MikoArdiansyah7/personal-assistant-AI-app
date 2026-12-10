package com.wakanakinme.aiservise.fps

/** One way of measuring FPS. Returns fps >= 0, or UNAVAILABLE / WARMING. */
interface FpsDetector {
    fun name(): String
    fun detail(): String
    fun reset()
    @Throws(Exception::class)
    fun measure(pkg: String?): Float

    companion object {
        const val UNAVAILABLE = -1f
        const val WARMING = -2f
    }
}
