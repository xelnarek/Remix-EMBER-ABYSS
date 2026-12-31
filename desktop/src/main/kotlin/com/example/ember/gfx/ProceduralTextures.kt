package com.example.ember.gfx

import com.example.ember.desktop.DesktopGL as GLES30
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class PbrTextureSet(
    val basaltAlbedo: Int,
    val basaltNormalHeight: Int,
    val basaltRoughness: Int,
    val bronzeAlbedo: Int,
    val bronzeNormalHeight: Int,
    val detailNormal: Int
) {
    fun release() {
        val ids = intArrayOf(
            basaltAlbedo, basaltNormalHeight, basaltRoughness,
            bronzeAlbedo, bronzeNormalHeight, detailNormal
        )
        GLES30.glDeleteTextures(ids.size, ids, 0)
    }
}

data class RawPbrTextures(
    val size: Int,
    val detailSize: Int,
    val basaltAlbedo: ByteArray,
    val basaltNormal: ByteArray,
    val basaltRough: ByteArray,
    val bronzeAlbedo: ByteArray,
    val bronzeNormal: ByteArray,
    val detailNormal: ByteArray
)

object ProceduralTextures {

    private const val GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE
    private const val GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FF

    /** Ultra-fast 4x4 placeholder uploaded in < 0.5ms so Frame 0 satisfies SurfaceSyncGroup instantly. */
    fun bakePlaceholder(): PbrTextureSet {
        fun solid(r: Int, g: Int, b: Int, a: Int = 255): Int {
            val px = ByteArray(4 * 4 * 4)
            for (i in 0 until 16) {
                px[i * 4] = r.toByte()
                px[i * 4 + 1] = g.toByte()
                px[i * 4 + 2] = b.toByte()
                px[i * 4 + 3] = a.toByte()
            }
            return uploadRgba(px, 4, false, 1f)
        }
        return PbrTextureSet(
            basaltAlbedo = solid(18, 17, 20),
            basaltNormalHeight = solid(128, 128, 255, 160),
            basaltRoughness = solid(92, 0, 220),
            bronzeAlbedo = solid(68, 48, 32, 120),
            bronzeNormalHeight = solid(128, 128, 255, 160),
            detailNormal = solid(128, 128, 255, 128)
        )
    }

    /** Pure CPU PBR synthesis safe to execute on a background thread (zero GL calls). */
    fun generateCpu(size: Int): RawPbrTextures {
        val clampedSize = size.coerceIn(128, 512)
        val detailSize = (clampedSize / 2).coerceIn(128, 256)

        val basaltHeight = FloatArray(clampedSize * clampedSize)
        val basaltAlbedoBytes = ByteArray(clampedSize * clampedSize * 4)
        val basaltRoughBytes = ByteArray(clampedSize * clampedSize * 4)

        val bronzeHeight = FloatArray(clampedSize * clampedSize)
        val bronzeAlbedoBytes = ByteArray(clampedSize * clampedSize * 4)

        val detailHeight = FloatArray(detailSize * detailSize)

        for (y in 0 until clampedSize) {
            val v = y.toFloat() / clampedSize
            for (x in 0 until clampedSize) {
                val u = x.toFloat() / clampedSize
                val idx = y * clampedSize + x

                val n1 = tileableFbm(u, v, 6f, 3)
                val crackDist = tileableVoronoiEdge(u, v, 5f)
                val fineCrackDist = tileableVoronoiEdge(u + 0.19f, v + 0.63f, 11f)
                val crackMask = (1f - (crackDist / 0.14f).coerceIn(0f, 1f))
                val microCrack = (1f - (fineCrackDist / 0.09f).coerceIn(0f, 1f)) * 0.42f
                val fine = tileableFbm(u, v, 18f, 3)
                // Carved gothic basalt flagstones with stepped bevel seams & corner diamond inlays
                val tileU = (u * 3f) % 1f
                val tileV = (v * 3f) % 1f
                val tileEdge = min(min(tileU, 1f - tileU), min(tileV, 1f - tileV))
                val mortar = if (tileEdge < 0.030f) 1f - tileEdge / 0.030f else 0f
                val bevel = if (tileEdge in 0.030f..0.072f) (tileEdge - 0.030f) / 0.042f else 1f
                val du = kotlin.math.abs(tileU - 0.5f)
                val dv = kotlin.math.abs(tileV - 0.5f)
                val runeCross = if (kotlin.math.abs((du + dv) - 0.34f) < 0.016f) 0.22f else 0f
                val cornerGem = if (du + dv > 0.80f && du + dv < 0.88f) 0.26f else 0f

                val h = (0.58f + n1 * 0.24f + fine * 0.10f - crackMask * 0.56f - microCrack * 0.22f - mortar * 0.36f - (1f - bevel) * 0.09f - runeCross * 0.48f - cornerGem * 0.24f).coerceIn(0f, 1f)
                basaltHeight[idx] = h

                // Deep volcanic obsidian basalt with warm ember mineral specks, engraved runes & chipped edges
                val slabTint = 0.046f + n1 * 0.068f - crackMask * 0.032f - mortar * 0.024f - runeCross * 0.016f
                val mineral = ((fine - 0.52f).coerceAtLeast(0f)) * 0.105f
                val edgeChip = if (tileEdge in 0.030f..0.056f && fine > 0.48f) 0.036f else 0f
                val brassInlay = if (cornerGem > 0.1f && crackMask < 0.3f) 0.048f else 0f
                val o = idx * 4
                basaltAlbedoBytes[o] = ((slabTint * 1.10f + mineral * 1.28f + edgeChip * 1.1f + brassInlay * 1.65f) * 255f).toInt().coerceIn(4, 255).toByte()
                basaltAlbedoBytes[o + 1] = ((slabTint * 0.96f + mineral * 0.82f + edgeChip * 0.95f + brassInlay * 1.10f) * 255f).toInt().coerceIn(4, 255).toByte()
                basaltAlbedoBytes[o + 2] = ((slabTint * 1.12f + mineral * 0.62f + edgeChip * 1.05f + brassInlay * 0.42f) * 255f).toInt().coerceIn(6, 255).toByte()
                basaltAlbedoBytes[o + 3] = 255.toByte()

                val puddle = tileableFbm(u + 0.31f, v + 0.17f, 3f, 2)
                val rough = if (puddle > 0.47f && crackMask < 0.28f && mortar < 0.2f) {
                    (0.05f + (1f - puddle) * 0.14f)
                } else {
                    (0.38f + fine * 0.30f + crackMask * 0.20f + microCrack * 0.14f + mortar * 0.16f - brassInlay * 2.2f)
                }.coerceIn(0.05f, 0.95f)
                val lavaVein = crackMask > 0.52f || (mortar > 0.70f && n1 > 0.55f) || (runeCross > 0.15f && n1 > 0.62f)
                basaltRoughBytes[o] = (rough * 255f).toInt().toByte()
                basaltRoughBytes[o + 1] = (if (lavaVein) 255 else 0).toByte()
                basaltRoughBytes[o + 2] = ((1f - crackMask * 0.85f - microCrack * 0.35f - mortar * 0.42f).coerceIn(0f, 1f) * 255f).toInt().toByte()
                basaltRoughBytes[o + 3] = 255.toByte()

                val plateU = (u * 4f) % 1f
                val plateV = (v * 4f) % 1f
                val edgeDist = min(min(plateU, 1f - plateU), min(plateV, 1f - plateV))
                val seam = if (edgeDist < 0.042f) 1f - edgeDist / 0.042f else 0f
                val goldTrim = if (edgeDist in 0.042f..0.088f || edgeDist in 0.115f..0.132f) 1f else 0f
                val rx = min(absDist(plateU, 0.14f), absDist(plateU, 0.86f))
                val ry = min(absDist(plateV, 0.14f), absDist(plateV, 0.86f))
                val rivet = if (sqrt(rx * rx + ry * ry) < 0.050f) 0.30f else 0f
                val wear = tileableFbm(u + 0.11f, v + 0.57f, 12f, 3)
                val brush = tileableFbm(u * 2.5f, v * 0.45f, 22f, 2)
                val tarnish = ((wear - 0.48f).coerceAtLeast(0f) * 2.2f + seam * 0.72f).coerceIn(0f, 1f)
                val patina = if (seam > 0.35f && wear > 0.52f) (seam - 0.35f) * 0.9f else 0f

                bronzeHeight[idx] = (0.56f + wear * 0.18f + brush * 0.08f + rivet + goldTrim * 0.11f - seam * 0.52f).coerceIn(0f, 1f)
                // Blackened Damascus steel + inlaid antique brass/gold double filigree + oxidized verdigris specks
                val br = (0.26f * (1f - tarnish) + 0.06f * tarnish + rivet * 0.34f + goldTrim * 0.28f + brush * 0.08f - patina * 0.08f).coerceIn(0f, 1f)
                val bg = (0.17f * (1f - tarnish) + 0.05f * tarnish + rivet * 0.24f + goldTrim * 0.19f + brush * 0.06f + patina * 0.14f).coerceIn(0f, 1f)
                val bb = (0.12f * (1f - tarnish) + 0.06f * tarnish + rivet * 0.12f + goldTrim * 0.07f + brush * 0.05f + patina * 0.16f).coerceIn(0f, 1f)
                bronzeAlbedoBytes[o] = (br * 255f).toInt().toByte()
                bronzeAlbedoBytes[o + 1] = (bg * 255f).toInt().toByte()
                bronzeAlbedoBytes[o + 2] = (bb * 255f).toInt().toByte()
                bronzeAlbedoBytes[o + 3] = (255f * (0.20f + wear * 0.24f + goldTrim * 0.42f + rivet * 0.85f)).toInt().coerceIn(0, 255).toByte()
            }
        }

        for (y in 0 until detailSize) {
            val v = y.toFloat() / detailSize
            for (x in 0 until detailSize) {
                val u = x.toFloat() / detailSize
                val g1 = tileableFbm(u, v, 14f, 3)
                val g2 = tileableVoronoiEdge(u + 0.4f, v + 0.2f, 12f)
                detailHeight[y * detailSize + x] = (g1 * 0.68f + g2 * 0.32f).coerceIn(0f, 1f)
            }
        }

        return RawPbrTextures(
            size = clampedSize,
            detailSize = detailSize,
            basaltAlbedo = basaltAlbedoBytes,
            basaltNormal = buildNormalHeightBytes(basaltHeight, clampedSize, 4.2f),
            basaltRough = basaltRoughBytes,
            bronzeAlbedo = bronzeAlbedoBytes,
            bronzeNormal = buildNormalHeightBytes(bronzeHeight, clampedSize, 3.4f),
            detailNormal = buildNormalHeightBytes(detailHeight, detailSize, 5.0f)
        )
    }

    /** Fast GL-thread upload of pre-generated CPU textures with mipmaps & anisotropy. */
    fun upload(raw: RawPbrTextures, anisoTarget: Float): PbrTextureSet {
        val hasAniso = GLES30.glGetString(GLES30.GL_EXTENSIONS)
            ?.contains("GL_EXT_texture_filter_anisotropic") == true
        val maxAniso = if (hasAniso) {
            val out = FloatArray(1)
            GLES30.glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, out, 0)
            min(anisoTarget, out[0].coerceAtLeast(1f))
        } else 1f

        return PbrTextureSet(
            basaltAlbedo = uploadRgba(raw.basaltAlbedo, raw.size, hasAniso, maxAniso),
            basaltNormalHeight = uploadRgba(raw.basaltNormal, raw.size, hasAniso, maxAniso),
            basaltRoughness = uploadRgba(raw.basaltRough, raw.size, hasAniso, maxAniso),
            bronzeAlbedo = uploadRgba(raw.bronzeAlbedo, raw.size, hasAniso, maxAniso),
            bronzeNormalHeight = uploadRgba(raw.bronzeNormal, raw.size, hasAniso, maxAniso),
            detailNormal = uploadRgba(raw.detailNormal, raw.detailSize, hasAniso, maxAniso)
        )
    }

    private fun buildNormalHeightBytes(height: FloatArray, size: Int, strength: Float): ByteArray {
        val out = ByteArray(size * size * 4)
        for (y in 0 until size) {
            val ym = (y - 1 + size) % size
            val yp = (y + 1) % size
            for (x in 0 until size) {
                val xm = (x - 1 + size) % size
                val xp = (x + 1) % size
                val dx = (height[y * size + xp] - height[y * size + xm]) * strength
                val dy = (height[yp * size + x] - height[ym * size + x]) * strength
                var nx = -dx
                var ny = -dy
                var nz = 1f
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
                nx /= len; ny /= len; nz /= len
                val o = (y * size + x) * 4
                out[o] = ((nx * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                out[o + 1] = ((ny * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                out[o + 2] = ((nz * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                out[o + 3] = (height[y * size + x] * 255f).toInt().coerceIn(0, 255).toByte()
            }
        }
        return out
    }

    private fun uploadRgba(bytes: ByteArray, size: Int, hasAniso: Boolean, maxAniso: Float): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        val buf = ByteBuffer.allocateDirect(bytes.size).apply { put(bytes); position(0) }
        GLES30.texImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            size, size, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf
        )
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        if (hasAniso && maxAniso > 1f) {
            GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, maxAniso)
        }
        return texId
    }

    private fun absDist(a: Float, b: Float): Float = kotlin.math.abs(a - b)

    private fun tileableFbm(u: Float, v: Float, baseFreq: Float, octaves: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var norm = 0f
        var freq = baseFreq
        for (o in 0 until octaves) {
            sum += tileableValueNoise(u * freq, v * freq, freq.toInt().coerceAtLeast(1)) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2f
        }
        return sum / norm
    }

    private fun tileableValueNoise(x: Float, y: Float, period: Int): Float {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val xf = x - xi
        val yf = y - yi
        val sx = xf * xf * (3f - 2f * xf)
        val sy = yf * yf * (3f - 2f * yf)
        val x0 = ((xi % period) + period) % period
        val x1 = (x0 + 1) % period
        val y0 = ((yi % period) + period) % period
        val y1 = (y0 + 1) % period
        val n00 = hash2(x0, y0)
        val n10 = hash2(x1, y0)
        val n01 = hash2(x0, y1)
        val n11 = hash2(x1, y1)
        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun tileableVoronoiEdge(u: Float, v: Float, freq: Float): Float {
        val period = freq.toInt().coerceAtLeast(1)
        val x = u * freq
        val y = v * freq
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        var f1 = 10f
        var f2 = 10f
        for (oy in -1..1) {
            for (ox in -1..1) {
                val cx = ((xi + ox) % period + period) % period
                val cy = ((yi + oy) % period + period) % period
                val px = xi + ox + 0.15f + 0.7f * hash2(cx, cy)
                val py = yi + oy + 0.15f + 0.7f * hash2(cx + 37, cy + 73)
                val dx = px - x
                val dy = py - y
                val d = sqrt(dx * dx + dy * dy)
                if (d < f1) {
                    f2 = f1
                    f1 = d
                } else if (d < f2) {
                    f2 = d
                }
            }
        }
        return (f2 - f1).coerceIn(0f, 1f)
    }

    private fun hash2(x: Int, y: Int): Float {
        var n = x * 374761393 + y * 668265263
        n = (n xor (n shr 13)) * 1274126177
        n = n xor (n shr 16)
        return (n and 0x7FFFFFFF).toFloat() / 0x7FFFFFFFL.toFloat()
    }
}
