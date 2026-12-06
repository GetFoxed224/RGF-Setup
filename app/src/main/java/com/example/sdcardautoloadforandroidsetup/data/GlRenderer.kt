package com.example.sdcardautoloadforandroidsetup.data

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20

/** 76j: the GPU's own name ("Adreno (TM) 740", "Mali-G52 MC2") from a throw-away 1x1 GL context; "" when it can't be read. */
object GlRenderer {
    @Volatile private var cached: String? = null

    fun read(): String {
        cached?.let { return it }
        val r = try {
            val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val v = IntArray(2)
            if (!EGL14.eglInitialize(d, v, 0, v, 1)) return ""
            val attr = intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE)
            val cfg = arrayOfNulls<EGLConfig>(1)
            val n = IntArray(1)
            EGL14.eglChooseConfig(d, attr, 0, cfg, 0, 1, n, 0)
            if (n[0] < 1 || cfg[0] == null) return ""
            val ctx = EGL14.eglCreateContext(d, cfg[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            val surf = EGL14.eglCreatePbufferSurface(d, cfg[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            EGL14.eglMakeCurrent(d, surf, surf, ctx)
            val s = GLES20.glGetString(GLES20.GL_RENDERER).orEmpty()
            EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(d, surf); EGL14.eglDestroyContext(d, ctx); EGL14.eglTerminate(d)
            s
        } catch (_: Throwable) { "" }
        cached = r
        return r
    }
}
