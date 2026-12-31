package com.example.ember.gfx

import android.opengl.GLES30
import android.util.Log

/**
 * Wrapper around an OpenGL ES 3.0 shader program with cached uniform locations
 * to avoid repeated JNI `glGetUniformLocation` lookups in the per-frame render loop.
 */
class GlProgram(vsSrc: String, fsSrc: String) {
    val id: Int
    private val uniformCache = HashMap<String, Int>(48)

    init {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vsSrc)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        id = GLES30.glCreateProgram()
        GLES30.glAttachShader(id, vs)
        GLES30.glAttachShader(id, fs)
        GLES30.glLinkProgram(id)
        val linked = IntArray(1)
        GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            Log.e(TAG, "Program link failed: ${GLES30.glGetProgramInfoLog(id)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
    }

    fun use() = GLES30.glUseProgram(id)

    fun loc(name: String): Int {
        val cached = uniformCache[name]
        if (cached != null) return cached
        val resolved = GLES30.glGetUniformLocation(id, name)
        uniformCache[name] = resolved
        return resolved
    }

    fun release() {
        uniformCache.clear()
        GLES30.glDeleteProgram(id)
    }

    private fun compile(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val ok = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            val label = if (type == GLES30.GL_VERTEX_SHADER) "VS" else "FS"
            Log.e(TAG, "$label compile failed: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    private companion object {
        const val TAG = "GlProgram"
    }
}
