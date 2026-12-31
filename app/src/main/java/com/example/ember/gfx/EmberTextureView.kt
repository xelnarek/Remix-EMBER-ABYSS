package com.example.ember.gfx

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.util.Log
import android.view.TextureView
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Callback interface executed exclusively on [EmberTextureView]'s dedicated EGL 3.0 thread.
 */
interface EmberRenderHostCallback {
    fun onContextCreated()
    fun onViewportChanged(width: Int, height: Int)
    fun onRenderFrame()
    fun targetFpsCap(): Int
    fun release()
}

/**
 * TextureView-backed EGL 3.0 render host replacing GLSurfaceView.
 * Eliminates SurfaceView hole-punching and SurfaceSyncGroup 1000ms window timeouts,
 * and replaces blocking sleeps inside draw calls with interruptible deadline pacing.
 */
class EmberTextureView(
    context: Context,
    private val callback: EmberRenderHostCallback
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var renderThread: EglRenderThread? = null

    init {
        isOpaque = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        surfaceTextureListener = this
        if (isAvailable) {
            startThreadIfNeeded(surfaceTexture, width, height)
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        startThreadIfNeeded(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.onSurfaceSizeChanged(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        renderThread?.onSurfaceDestroyed()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    fun onResume() {
        renderThread?.setPaused(false)
    }

    fun onPause() {
        renderThread?.setPaused(true)
    }

    fun queueEvent(runnable: Runnable) {
        renderThread?.queueEvent(runnable)
    }

    fun shutdown() {
        val thread = renderThread ?: return
        renderThread = null
        thread.requestExit()
    }

    private fun startThreadIfNeeded(surface: SurfaceTexture?, width: Int, height: Int) {
        if (surface == null) return
        val existing = renderThread
        if (existing != null && existing.isAlive) {
            existing.onSurfaceAvailable(surface, width, height)
            return
        }
        renderThread = EglRenderThread(callback, surface, width, height).also { it.start() }
    }

    private class EglRenderThread(
        private val callback: EmberRenderHostCallback,
        initialSurface: SurfaceTexture,
        initialWidth: Int,
        initialHeight: Int
    ) : Thread("EmberEGLThread") {

        private val lock = Object()
        private val events = ConcurrentLinkedQueue<Runnable>()

        private var surfaceTexture: SurfaceTexture? = initialSurface
        private var pendingWidth = initialWidth.coerceAtLeast(1)
        private var pendingHeight = initialHeight.coerceAtLeast(1)
        private var sizeDirty = true
        private var surfaceChanged = true
        private var paused = false
        private var exitRequested = false
        private var surfaceReleasedAck = false

        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglConfig: EGLConfig? = null
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var contextInitialized = false

        fun onSurfaceAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            synchronized(lock) {
                surfaceTexture = surface
                pendingWidth = width.coerceAtLeast(1)
                pendingHeight = height.coerceAtLeast(1)
                surfaceChanged = true
                sizeDirty = true
                surfaceReleasedAck = false
                lock.notifyAll()
            }
        }

        fun onSurfaceSizeChanged(width: Int, height: Int) {
            synchronized(lock) {
                pendingWidth = width.coerceAtLeast(1)
                pendingHeight = height.coerceAtLeast(1)
                sizeDirty = true
                lock.notifyAll()
            }
        }

        fun onSurfaceDestroyed() {
            synchronized(lock) {
                surfaceTexture = null
                surfaceChanged = true
                surfaceReleasedAck = false
                lock.notifyAll()
                val deadline = System.currentTimeMillis() + 450L
                while (!surfaceReleasedAck && isAlive && !exitRequested) {
                    val waitMs = deadline - System.currentTimeMillis()
                    if (waitMs <= 0L) break
                    runCatching { lock.wait(waitMs) }
                }
            }
        }

        fun setPaused(value: Boolean) {
            synchronized(lock) {
                paused = value
                lock.notifyAll()
            }
        }

        fun queueEvent(runnable: Runnable) {
            events.add(runnable)
            synchronized(lock) {
                lock.notifyAll()
            }
        }

        fun requestExit() {
            synchronized(lock) {
                exitRequested = true
                lock.notifyAll()
            }
            if (currentThread() != this) {
                runCatching { join(600L) }
            }
        }

        override fun run() {
            var nextFrameDeadlineNs = System.nanoTime()
            try {
                while (true) {
                    var drainEventsOnly = false
                    var st: SurfaceTexture?
                    var w: Int
                    var h: Int
                    var needSurfaceRebuild: Boolean
                    var needSizeCallback: Boolean

                    synchronized(lock) {
                        while (!exitRequested) {
                            if (surfaceTexture == null && surfaceChanged && eglSurface != EGL14.EGL_NO_SURFACE) {
                                break
                            }
                            if (!events.isEmpty() && eglContext != EGL14.EGL_NO_CONTEXT) {
                                drainEventsOnly = (paused || surfaceTexture == null)
                                break
                            }
                            if (!paused && surfaceTexture != null) {
                                break
                            }
                            if (surfaceTexture == null) {
                                surfaceReleasedAck = true
                                lock.notifyAll()
                            }
                            runCatching { lock.wait() }
                        }
                        if (exitRequested) break

                        st = surfaceTexture
                        w = pendingWidth
                        h = pendingHeight
                        needSurfaceRebuild = surfaceChanged
                        needSizeCallback = sizeDirty
                        surfaceChanged = false
                        sizeDirty = false
                    }

                    if (st == null) {
                        if (needSurfaceRebuild) {
                            destroyEglSurface()
                        }
                        synchronized(lock) {
                            surfaceReleasedAck = true
                            lock.notifyAll()
                        }
                        drainQueuedEvents()
                        continue
                    }

                    if (eglDisplay == EGL14.EGL_NO_DISPLAY && !initEglContext()) {
                        Log.e(TAG, "Failed to initialize EGL 3.0 display/context")
                        return
                    }

                    if (needSurfaceRebuild || eglSurface == EGL14.EGL_NO_SURFACE) {
                        destroyEglSurface()
                        if (!createEglSurface(st)) {
                            synchronized(lock) {
                                runCatching { lock.wait(32L) }
                            }
                            continue
                        }
                        if (!contextInitialized) {
                            callback.onContextCreated()
                            contextInitialized = true
                        }
                        needSizeCallback = true
                    }

                    if (needSizeCallback) {
                        callback.onViewportChanged(w, h)
                    }

                    drainQueuedEvents()
                    if (drainEventsOnly) continue

                    val frameStartNs = System.nanoTime()
                    callback.onRenderFrame()
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    // Deadline-based pacing outside the swap transaction
                    val cap = callback.targetFpsCap()
                    if (cap > 0) {
                        val periodNs = 1_000_000_000L / cap
                        nextFrameDeadlineNs = maxOf(nextFrameDeadlineNs + periodNs, frameStartNs)
                        val remainNs = nextFrameDeadlineNs - System.nanoTime()
                        if (remainNs > 1_000_000L) {
                            val waitMs = remainNs / 1_000_000L
                            val waitNs = (remainNs % 1_000_000L).toInt()
                            synchronized(lock) {
                                if (!exitRequested && !paused && events.isEmpty() && !surfaceChanged && !sizeDirty) {
                                    runCatching { lock.wait(waitMs, waitNs) }
                                }
                            }
                        }
                    } else {
                        nextFrameDeadlineNs = System.nanoTime()
                    }
                }
            } finally {
                if (eglContext != EGL14.EGL_NO_CONTEXT && eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                }
                drainQueuedEvents()
                if (contextInitialized) {
                    runCatching { callback.release() }
                }
                destroyEglAll()
                synchronized(lock) {
                    surfaceReleasedAck = true
                    lock.notifyAll()
                }
            }
        }

        private fun drainQueuedEvents() {
            while (true) {
                val task = events.poll() ?: break
                runCatching { task.run() }
            }
        }

        private fun initEglContext(): Boolean {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return false
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return false
            eglDisplay = display

            val config = chooseConfig(display, EGL_OPENGL_ES3_BIT_KHR)
                ?: chooseConfig(display, EGL14.EGL_OPENGL_ES2_BIT)
                ?: return false
            eglConfig = config

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
            val ctx = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (ctx == null || ctx == EGL14.EGL_NO_CONTEXT) {
                Log.e(TAG, "eglCreateContext ES3 failed: ${EGL14.eglGetError()}")
                return false
            }
            eglContext = ctx
            return true
        }

        private fun chooseConfig(display: EGLDisplay, renderableType: Int): EGLConfig? {
            val attribs24 = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 24,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_RENDERABLE_TYPE, renderableType,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            if (EGL14.eglChooseConfig(display, attribs24, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                return configs[0]
            }
            val attribs16 = attribs24.copyOf().also { it[9] = 16 }
            if (EGL14.eglChooseConfig(display, attribs16, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                return configs[0]
            }
            return null
        }

        private fun createEglSurface(surface: SurfaceTexture): Boolean {
            val cfg = eglConfig ?: return false
            val surfAttribs = intArrayOf(EGL14.EGL_NONE)
            val s = runCatching {
                EGL14.eglCreateWindowSurface(eglDisplay, cfg, surface, surfAttribs, 0)
            }.getOrNull() ?: return false
            if (s == EGL14.EGL_NO_SURFACE) return false
            eglSurface = s
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                Log.e(TAG, "eglMakeCurrent failed: ${EGL14.eglGetError()}")
                destroyEglSurface()
                return false
            }
            // Disable blocking swap intervals if driver supports it; pacing is managed above
            runCatching { EGL14.eglSwapInterval(eglDisplay, 1) }
            return true
        }

        private fun destroyEglSurface() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
            }
            eglSurface = EGL14.EGL_NO_SURFACE
        }

        private fun destroyEglAll() {
            destroyEglSurface()
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
                EGL14.eglTerminate(eglDisplay)
            }
            eglContext = EGL14.EGL_NO_CONTEXT
            eglDisplay = EGL14.EGL_NO_DISPLAY
            eglConfig = null
        }
    }

    private companion object {
        const val TAG = "EmberTextureView"
        const val EGL_OPENGL_ES3_BIT_KHR = 0x0040
    }
}
