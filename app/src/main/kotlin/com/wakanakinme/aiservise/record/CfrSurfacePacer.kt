package com.wakanakinme.aiservise.record

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.view.Surface
import com.wakanakinme.aiservise.core.Dbg
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/**
 * Enforces strict Constant Frame Rate (CFR) screen capture using an EGL14 + GLES20 pipeline.
 *
 * MediaProjection's VirtualDisplay renders into a SurfaceTexture; a dedicated GL pacing thread
 * samples/repeats the latest frame onto the MediaCodec input Surface at a fixed cadence
 * (`1_000_000_000L / targetFps` ns) with monotonic `eglPresentationTimeANDROID` timestamps.
 *
 * - If a game dips below `targetFps` (e.g. 30 fps during a 60 fps recording), identical frames are
 *   cleanly paced at exact 16.67ms intervals for smooth, stutter-free playback.
 * - If a game runs above `targetFps` (e.g. 90-144 fps during a 30/60 fps recording), intermediate
 *   frames are collapsed into the latest buffer so the encoder stays locked at `targetFps` without
 *   overloading the device.
 */
internal class CfrSurfacePacer(
    private val encoderSurface: Surface,
    private val width: Int,
    private val height: Int,
    targetFps: Int,
    private val onFramePaced: (() -> Unit)? = null,
) {
    val targetFps: Int = targetFps.coerceIn(15, 120)

    @Volatile
    var inputSurface: Surface? = null
        private set

    private var surfaceTexture: SurfaceTexture? = null
    private var cbThread: HandlerThread? = null
    private var glThread: Thread? = null

    private val running = AtomicBoolean(false)
    private val frameAvailable = AtomicBoolean(false)
    private val frameSignal = Object()
    private val initReady = CountDownLatch(1)

    @Volatile
    private var initError: Throwable? = null

    @Volatile
    var renderedFrames: Long = 0L
        private set

    fun start(): Boolean {
        if (running.getAndSet(true)) return inputSurface != null
        val ht = HandlerThread("wk-cfr-cb").apply { start() }
        cbThread = ht
        val cbHandler = Handler(ht.looper)

        val t = Thread({ runGlLoop(cbHandler) }, "wk-cfr-gl")
        glThread = t
        t.start()

        val ok = try {
            initReady.await(2500L, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            false
        }
        if (!ok || initError != null || inputSurface == null) {
            Dbg.d(TAG, "CFR GL gagal dimulai: ${initError ?: "timeout"}")
            stop()
            return false
        }
        return true
    }

    fun stop() {
        running.set(false)
        synchronized(frameSignal) {
            frameSignal.notifyAll()
        }
        val t = glThread
        glThread = null
        if (t != null) {
            try {
                t.interrupt()
            } catch (_: Throwable) {
            }
            try {
                t.join(1800L)
            } catch (_: InterruptedException) {
            }
        }
        try {
            cbThread?.quitSafely()
        } catch (_: Throwable) {
        }
        cbThread = null
    }

    private fun runGlLoop(cbHandler: Handler) {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_MORE_FAVORABLE)
        } catch (_: Throwable) {
        }

        var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        var texId = 0
        var program = 0

        try {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay === EGL14.EGL_NO_DISPLAY) error("eglGetDisplay gagal")
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                error("eglInitialize gagal")
            }

            val cfgAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL_RECORDABLE_ANDROID, 1,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(eglDisplay, cfgAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
                error("eglChooseConfig gagal")
            }
            val cfg = configs[0] ?: error("EGLConfig null")

            val ctxAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE,
            )
            eglContext = EGL14.eglCreateContext(eglDisplay, cfg, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (eglContext === EGL14.EGL_NO_CONTEXT) error("eglCreateContext gagal")

            val surfAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, cfg, encoderSurface, surfAttribs, 0)
            if (eglSurface === EGL14.EGL_NO_SURFACE) error("eglCreateWindowSurface gagal")

            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                error("eglMakeCurrent gagal")
            }

            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            texId = textures[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val st = SurfaceTexture(texId).apply {
                setDefaultBufferSize(width, height)
                setOnFrameAvailableListener({
                    frameAvailable.set(true)
                    synchronized(frameSignal) {
                        frameSignal.notifyAll()
                    }
                }, cbHandler)
            }
            surfaceTexture = st
            inputSurface = Surface(st)

            program = buildProgram()
            val posLoc = GLES20.glGetAttribLocation(program, "aPos")
            val texLoc = GLES20.glGetAttribLocation(program, "aTex")
            val texMatLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")

            val quadBuf = createQuadBuffer()
            val texMatrix = FloatArray(16)
            android.opengl.Matrix.setIdentityM(texMatrix, 0)

            // Bind static GL state once outside the frame loop to avoid per-frame driver overhead.
            GLES20.glViewport(0, 0, width, height)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_DITHER)
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texId)
            GLES20.glUniformMatrix4fv(texMatLoc, 1, false, texMatrix, 0)
            quadBuf.position(0)
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuf)
            quadBuf.position(2)
            GLES20.glEnableVertexAttribArray(texLoc)
            GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuf)

            initReady.countDown()

            val intervalNs = 1_000_000_000L / targetFps
            // Allow 36% early-burst tolerance (~6 ms at 60 fps) so 60 Hz jitter and 90/120 Hz 3:2
            // pulldown frames (e.g. 11.1 ms) pass immediately while keeping 120 fps games capped.
            val burstNs = (intervalNs * 36L) / 100L
            val idleKeepaliveNs = 250_000_000L
            var nextTickNs = 0L
            var gotFirstFrame = false
            var lastDrawNs = 0L
            var lastPtsNs = 0L

            while (running.get()) {
                val nowNs = System.nanoTime()
                val hasPending = frameAvailable.get()
                if (!hasPending && !gotFirstFrame) {
                    synchronized(frameSignal) {
                        if (running.get() && !frameAvailable.get()) {
                            try {
                                frameSignal.wait(100L)
                            } catch (_: InterruptedException) {
                            }
                        }
                    }
                    if (!running.get()) break
                    if (!frameAvailable.get()) continue
                } else if (!hasPending && gotFirstFrame) {
                    val sinceDrawNs = nowNs - lastDrawNs
                    val remainingIdleNs = idleKeepaliveNs - sinceDrawNs
                    if (remainingIdleNs > 1_500_000L) {
                        val waitNs = remainingIdleNs - 1_000_000L
                        val ms = waitNs / 1_000_000L
                        val ns = (waitNs % 1_000_000L).toInt()
                        synchronized(frameSignal) {
                            if (running.get() && !frameAvailable.get()) {
                                try {
                                    frameSignal.wait(ms, ns)
                                } catch (_: InterruptedException) {
                                }
                            }
                        }
                        if (!running.get()) break
                    }
                } else if (gotFirstFrame && nextTickNs > 0L) {
                    val allowAtNs = nextTickNs - burstNs
                    val waitNs = allowAtNs - nowNs
                    if (waitNs > 1_500_000L) {
                        val adjNs = waitNs - 1_000_000L
                        val ms = adjNs / 1_000_000L
                        val ns = (adjNs % 1_000_000L).toInt()
                        synchronized(frameSignal) {
                            if (running.get()) {
                                try {
                                    frameSignal.wait(ms, ns)
                                } catch (_: InterruptedException) {
                                }
                            }
                        }
                        if (!running.get()) break
                        if (frameAvailable.get() && System.nanoTime() < allowAtNs) {
                            continue
                        }
                    } else if (waitNs > 0L && hasPending) {
                        val ms = waitNs / 1_000_000L
                        val ns = (waitNs % 1_000_000L).toInt()
                        synchronized(frameSignal) {
                            if (running.get()) {
                                try {
                                    frameSignal.wait(ms, ns)
                                } catch (_: InterruptedException) {
                                }
                            }
                        }
                        if (!running.get()) break
                    }
                }

                val hasNewFrame = frameAvailable.getAndSet(false)
                if (hasNewFrame) {
                    try {
                        st.updateTexImage()
                        st.getTransformMatrix(texMatrix)
                        GLES20.glUniformMatrix4fv(texMatLoc, 1, false, texMatrix, 0)
                        gotFirstFrame = true
                    } catch (_: Throwable) {
                    }
                }

                val renderNowNs = System.nanoTime()
                val elapsedSinceDraw = renderNowNs - lastDrawNs
                if (gotFirstFrame && (hasNewFrame || lastDrawNs == 0L || elapsedSinceDraw >= idleKeepaliveNs)) {
                    val ptsNs = if (lastPtsNs == 0L) renderNowNs else max(lastPtsNs + 1_000_000L, renderNowNs)
                    val prevTickNs = nextTickNs
                    lastDrawNs = renderNowNs
                    // Advance on a fixed grid (never past driver swap latency) to prevent drift below targetFps.
                    nextTickNs = if (prevTickNs == 0L || elapsedSinceDraw >= idleKeepaliveNs) {
                        renderNowNs + intervalNs
                    } else {
                        max(prevTickNs + intervalNs, renderNowNs)
                    }
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                    EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, ptsNs)
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                    lastPtsNs = ptsNs
                    renderedFrames++
                    onFramePaced?.invoke()
                }
            }
        } catch (t: Throwable) {
            initError = t
            initReady.countDown()
            Dbg.d(TAG, "CFR GL loop error: $t")
        } finally {
            try {
                surfaceTexture?.setOnFrameAvailableListener(null)
            } catch (_: Throwable) {
            }
            try {
                inputSurface?.release()
            } catch (_: Throwable) {
            }
            inputSurface = null
            try {
                surfaceTexture?.release()
            } catch (_: Throwable) {
            }
            surfaceTexture = null

            if (program != 0) {
                try {
                    GLES20.glDeleteProgram(program)
                } catch (_: Throwable) {
                }
            }
            if (texId != 0) {
                try {
                    GLES20.glDeleteTextures(1, intArrayOf(texId), 0)
                } catch (_: Throwable) {
                }
            }
            if (eglDisplay !== EGL14.EGL_NO_DISPLAY) {
                try {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                } catch (_: Throwable) {
                }
                if (eglSurface !== EGL14.EGL_NO_SURFACE) {
                    try {
                        EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    } catch (_: Throwable) {
                    }
                }
                if (eglContext !== EGL14.EGL_NO_CONTEXT) {
                    try {
                        EGL14.eglDestroyContext(eglDisplay, eglContext)
                    } catch (_: Throwable) {
                    }
                }
                try {
                    EGL14.eglTerminate(eglDisplay)
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun buildProgram(): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            error("GL link gagal: $log")
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("GL compile gagal: $log")
        }
        return shader
    }

    private fun createQuadBuffer(): FloatBuffer {
        // x, y, u, v (standard full-screen triangle strip)
        val coords = floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            1f, 1f, 1f, 1f,
        )
        return ByteBuffer.allocateDirect(coords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(coords)
                position(0)
            }
    }

    companion object {
        private const val TAG = "rec-cfr"
        private const val EGL_RECORDABLE_ANDROID = 0x3142

        private const val VERTEX_SHADER = """
            attribute vec2 aPos;
            attribute vec2 aTex;
            uniform mat4 uTexMatrix;
            varying vec2 vTex;
            void main() {
                gl_Position = vec4(aPos, 0.0, 1.0);
                vec4 t = uTexMatrix * vec4(aTex, 0.0, 1.0);
                vTex = t.xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uTex;
            varying vec2 vTex;
            void main() {
                gl_FragColor = texture2D(uTex, vTex);
            }
        """
    }
}
