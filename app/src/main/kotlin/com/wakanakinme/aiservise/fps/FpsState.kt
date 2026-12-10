package com.wakanakinme.aiservise.fps

/** Immutable snapshot of the FPS pipeline. Only OK carries a measured number. */
class FpsState private constructor(
    @JvmField val kind: Int,
    @JvmField val fps: Float,
    @JvmField val source: String,
    @JvmField val detail: String
) {
    @JvmField
    val time: Long = System.currentTimeMillis()

    fun ok(): Boolean = kind == OK

    fun headline(): String = when (kind) {
        IDLE -> "Pengukuran dihentikan"
        PAUSED -> "Layar mati, pengukuran dijeda"
        NO_SHIZUKU -> "Butuh Shizuku untuk mengukur"
        WARMING -> "Mengukur…"
        OK -> "Terukur"
        else -> "Data FPS tidak tersedia"
    }

    companion object {
        const val IDLE = 0
        const val PAUSED = 1
        const val NO_SHIZUKU = 2
        const val WARMING = 3
        const val OK = 4
        const val UNAVAILABLE = 5

        @JvmStatic
        fun of(kind: Int, fps: Float, source: String?, detail: String?): FpsState =
            FpsState(kind, fps, source ?: "", detail ?: "")
    }
}
