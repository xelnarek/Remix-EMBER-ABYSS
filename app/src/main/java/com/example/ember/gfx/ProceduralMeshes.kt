package com.example.ember.gfx

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class MeshBuffer(vertices: FloatArray, indices: IntArray) {
    val vao: Int
    val vbo: Int
    val ebo: Int
    val indexCount = indices.size

    init {
        val vaoArr = IntArray(1)
        val bufArr = IntArray(2)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(2, bufArr, 0)
        vao = vaoArr[0]
        vbo = bufArr[0]
        ebo = bufArr[1]

        val vBuf: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(vertices); position(0) }
        val iBuf: IntBuffer = ByteBuffer.allocateDirect(indices.size * 4)
            .order(ByteOrder.nativeOrder()).asIntBuffer().apply { put(indices); position(0) }

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 4, iBuf, GLES30.GL_STATIC_DRAW)

        val stride = 8 * 4 // pos(3) + normal(3) + uv(2)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
    }

    fun release() {
        GLES30.glDeleteBuffers(2, intArrayOf(vbo, ebo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    }
}

class MeshLibrary {
    private val builtMeshes = ArrayList<MeshBuffer>(64)
    private var initCursor = 0

    private inline fun build(fn: () -> MeshBuffer): MeshBuffer = fn().also { builtMeshes.add(it) }

    val fullscreenQuad = build { ProceduralMeshes.fullscreenQuad() }

    lateinit var arenaFloor: MeshBuffer
    lateinit var column: MeshBuffer
    lateinit var obelisk: MeshBuffer
    lateinit var cathedralArch: MeshBuffer
    lateinit var banner: MeshBuffer
    lateinit var bell: MeshBuffer
    lateinit var coverPillar: MeshBuffer
    lateinit var sarcophagusWall: MeshBuffer
    lateinit var ironBarrier: MeshBuffer
    lateinit var monolith: MeshBuffer
    lateinit var ossuaryTotem: MeshBuffer
    lateinit var squid: MeshBuffer
    lateinit var spider: MeshBuffer
    lateinit var oracle: MeshBuffer
    lateinit var cultist: MeshBuffer
    lateinit var wraith: MeshBuffer
    lateinit var juggernaut: MeshBuffer
    lateinit var leech: MeshBuffer
    lateinit var seraph: MeshBuffer
    lateinit var sentinel: MeshBuffer
    lateinit var herald: MeshBuffer
    lateinit var matriarch: MeshBuffer
    lateinit var inquisitor: MeshBuffer
    lateinit var sapper: MeshBuffer
    lateinit var mortar: MeshBuffer
    lateinit var riftweaver: MeshBuffer
    lateinit var harpooner: MeshBuffer
    lateinit var gatekeeper: MeshBuffer
    lateinit var archon: MeshBuffer
    lateinit var cinderMite: MeshBuffer
    lateinit var ashMarksman: MeshBuffer
    lateinit var ironPhalanx: MeshBuffer
    lateinit var plagueCenser: MeshBuffer
    lateinit var executioner: MeshBuffer
    lateinit var distantSpire: MeshBuffer
    lateinit var pylon: MeshBuffer
    lateinit var shrine: MeshBuffer
    lateinit var reliquaryUrn: MeshBuffer
    lateinit var weapon: MeshBuffer
    lateinit var weaponLancer: MeshBuffer
    lateinit var weaponReaper: MeshBuffer
    lateinit var weaponCantor: MeshBuffer
    lateinit var weaponSunburst: MeshBuffer
    lateinit var weaponMortar: MeshBuffer
    lateinit var weaponBastion: MeshBuffer
    lateinit var weaponStormGlaive: MeshBuffer
    lateinit var weaponAshCenser: MeshBuffer
    lateinit var weaponEclipseScythe: MeshBuffer
    lateinit var weaponImpale: MeshBuffer
    lateinit var weaponRimeConduit: MeshBuffer
    lateinit var weaponPrismSplitter: MeshBuffer
    lateinit var weaponPenanceRipper: MeshBuffer
    lateinit var weaponTriggerHammer: MeshBuffer
    lateinit var weaponBoltCarrier: MeshBuffer
    lateinit var weaponChamberCore: MeshBuffer
    lateinit var weaponGauntlet: MeshBuffer
    lateinit var weaponTriggerFinger: MeshBuffer
    lateinit var weaponCoreRing: MeshBuffer
    lateinit var muzzleFlare: MeshBuffer
    lateinit var projBolt: MeshBuffer
    lateinit var projCrescent: MeshBuffer
    lateinit var projLance: MeshBuffer
    lateinit var projSawblade: MeshBuffer
    lateinit var projMortarShell: MeshBuffer
    lateinit var projHarpoon: MeshBuffer
    lateinit var projFrostCrystal: MeshBuffer
    lateinit var projPrismOrb: MeshBuffer
    lateinit var sparkShard: MeshBuffer
    lateinit var impactRing: MeshBuffer
    lateinit var gem: MeshBuffer
    lateinit var sphere: MeshBuffer
    lateinit var lightShaft: MeshBuffer
    lateinit var pedestal: MeshBuffer

    val isReady: Boolean
        get() = initCursor >= 73

    fun initNextBatch(count: Int) {
        repeat(count) {
            when (initCursor) {
                0 -> arenaFloor = build { ProceduralMeshes.arenaDisc(radius = 43.2f, segments = 64, rings = 22) }
                1 -> column = build { ProceduralMeshes.brutalistColumn(height = 24f, baseR = 1.65f, sides = 8) }
                2 -> obelisk = build { ProceduralMeshes.obelisk(height = 44f, width = 3.6f) }
                3 -> cathedralArch = build { ProceduralMeshes.cathedralArch(span = 80f, height = 28f, thickness = 1.35f) }
                4 -> banner = build { ProceduralMeshes.banner(width = 2.4f, height = 8.4f, segY = 12) }
                5 -> bell = build { ProceduralMeshes.cathedralBell(height = 4.6f, radius = 2.35f) }
                6 -> coverPillar = build { ProceduralMeshes.brokenCryptPillar() }
                7 -> sarcophagusWall = build { ProceduralMeshes.sarcophagusCover() }
                8 -> ironBarrier = build { ProceduralMeshes.ironForgeBarrier() }
                9 -> monolith = build { ProceduralMeshes.bloodMonolith() }
                10 -> ossuaryTotem = build { ProceduralMeshes.ossuaryTotem() }
                11 -> squid = build { ProceduralMeshes.enemySquid() }
                12 -> spider = build { ProceduralMeshes.enemySpider() }
                13 -> oracle = build { ProceduralMeshes.enemyOracle() }
                14 -> cultist = build { ProceduralMeshes.enemyCultist() }
                15 -> wraith = build { ProceduralMeshes.enemyWraith() }
                16 -> juggernaut = build { ProceduralMeshes.enemyJuggernaut() }
                17 -> leech = build { ProceduralMeshes.enemyLeech() }
                18 -> seraph = build { ProceduralMeshes.enemySeraph() }
                19 -> sentinel = build { ProceduralMeshes.enemySentinel() }
                20 -> herald = build { ProceduralMeshes.miniBossHerald() }
                21 -> matriarch = build { ProceduralMeshes.miniBossMatriarch() }
                22 -> inquisitor = build { ProceduralMeshes.miniBossInquisitor() }
                23 -> sapper = build { ProceduralMeshes.enemySapper() }
                24 -> mortar = build { ProceduralMeshes.enemyMortar() }
                25 -> riftweaver = build { ProceduralMeshes.enemyRiftweaver() }
                26 -> harpooner = build { ProceduralMeshes.enemyHarpooner() }
                27 -> gatekeeper = build { ProceduralMeshes.enemyGatekeeper() }
                28 -> archon = build { ProceduralMeshes.enemyArchon() }
                29 -> distantSpire = build { ProceduralMeshes.distantSpire() }
                30 -> pylon = build { ProceduralMeshes.arcanePylon() }
                31 -> shrine = build { ProceduralMeshes.roguelikeShrine() }
                32 -> weapon = build { ProceduralMeshes.fppWeapon() }
                33 -> weaponLancer = build { ProceduralMeshes.fppWeaponLancer() }
                34 -> weaponReaper = build { ProceduralMeshes.fppWeaponReaper() }
                35 -> weaponCantor = build { ProceduralMeshes.fppWeaponCantor() }
                36 -> weaponSunburst = build { ProceduralMeshes.fppWeaponSunburst() }
                37 -> weaponMortar = build { ProceduralMeshes.fppWeaponMortar() }
                38 -> weaponBastion = build { ProceduralMeshes.fppWeaponBastion() }
                39 -> weaponStormGlaive = build { ProceduralMeshes.fppWeaponStormGlaive() }
                40 -> weaponAshCenser = build { ProceduralMeshes.fppWeaponAshCenser() }
                41 -> weaponEclipseScythe = build { ProceduralMeshes.fppWeaponEclipseScythe() }
                42 -> weaponTriggerHammer = build { ProceduralMeshes.fppWeaponTriggerHammer() }
                43 -> weaponCoreRing = build { ProceduralMeshes.fppWeaponCoreRing() }
                44 -> muzzleFlare = build { ProceduralMeshes.fppMuzzleFlare() }
                45 -> projBolt = build { ProceduralMeshes.projectileBolt() }
                46 -> projCrescent = build { ProceduralMeshes.projectileCrescent() }
                47 -> sparkShard = build { ProceduralMeshes.sparkShard() }
                48 -> gem = build { ProceduralMeshes.octahedron(0.32f, 0.56f) }
                49 -> sphere = build { ProceduralMeshes.sphere(1.0f, 12, 16) }
                50 -> lightShaft = build { ProceduralMeshes.coneOpen(topR = 1.4f, botR = 8.4f, height = 28f, seg = 18) }
                51 -> pedestal = build { ProceduralMeshes.pedestal() }
                52 -> weaponBoltCarrier = build { ProceduralMeshes.fppWeaponBoltCarrier() }
                53 -> weaponChamberCore = build { ProceduralMeshes.fppWeaponChamberCore() }
                54 -> weaponGauntlet = build { ProceduralMeshes.fppWeaponGauntlet() }
                55 -> weaponTriggerFinger = build { ProceduralMeshes.fppWeaponTriggerFinger() }
                56 -> cinderMite = build { ProceduralMeshes.enemyCinderMite() }
                57 -> ashMarksman = build { ProceduralMeshes.enemyAshMarksman() }
                58 -> ironPhalanx = build { ProceduralMeshes.enemyIronPhalanx() }
                59 -> plagueCenser = build { ProceduralMeshes.enemyPlagueCenser() }
                60 -> executioner = build { ProceduralMeshes.miniBossExecutioner() }
                61 -> weaponImpale = build { ProceduralMeshes.fppWeaponImpale() }
                62 -> weaponRimeConduit = build { ProceduralMeshes.fppWeaponRimeConduit() }
                63 -> weaponPrismSplitter = build { ProceduralMeshes.fppWeaponPrismSplitter() }
                64 -> weaponPenanceRipper = build { ProceduralMeshes.fppWeaponPenanceRipper() }
                65 -> projLance = build { ProceduralMeshes.projectileLanceNeedle() }
                66 -> projSawblade = build { ProceduralMeshes.projectileSawblade() }
                67 -> projMortarShell = build { ProceduralMeshes.projectileMortarShell() }
                68 -> projHarpoon = build { ProceduralMeshes.projectileHarpoonBolt() }
                69 -> projFrostCrystal = build { ProceduralMeshes.projectileFrostCrystal() }
                70 -> projPrismOrb = build { ProceduralMeshes.projectilePrismOrb() }
                71 -> reliquaryUrn = build { ProceduralMeshes.reliquaryUrn() }
                72 -> impactRing = build { ProceduralMeshes.impactRing() }
                else -> return
            }
            initCursor++
        }
    }

    fun release() {
        builtMeshes.forEach { it.release() }
        builtMeshes.clear()
        initCursor = 0
    }
}

private class MeshBuilder {
    private val verts = ArrayList<Float>(1024)
    private val inds = ArrayList<Int>(1536)

    fun vert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float): Int {
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
        val idx = verts.size / 8
        verts.add(x); verts.add(y); verts.add(z)
        verts.add(nx / len); verts.add(ny / len); verts.add(nz / len)
        verts.add(u); verts.add(v)
        return idx
    }

    fun tri(a: Int, b: Int, c: Int) {
        inds.add(a); inds.add(b); inds.add(c)
    }

    fun quad(a: Int, b: Int, c: Int, d: Int) {
        tri(a, b, c); tri(a, c, d)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val faces = arrayOf(
            floatArrayOf(0f, 0f, 1f, -hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz),
            floatArrayOf(0f, 0f, -1f, hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz),
            floatArrayOf(1f, 0f, 0f, hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz),
            floatArrayOf(-1f, 0f, 0f, -hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz),
            floatArrayOf(0f, 1f, 0f, -hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz),
            floatArrayOf(0f, -1f, 0f, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz)
        )
        for (f in faces) {
            val a = vert(cx + f[3], cy + f[4], cz + f[5], f[0], f[1], f[2], 0f, 0f)
            val b = vert(cx + f[6], cy + f[7], cz + f[8], f[0], f[1], f[2], 1f, 0f)
            val c = vert(cx + f[9], cy + f[10], cz + f[11], f[0], f[1], f[2], 1f, 1f)
            val d = vert(cx + f[12], cy + f[13], cz + f[14], f[0], f[1], f[2], 0f, 1f)
            quad(a, b, c, d)
        }
    }

    fun addLathe(
        radii: FloatArray,
        heights: FloatArray,
        sides: Int,
        cx: Float = 0f,
        cy: Float = 0f,
        cz: Float = 0f
    ) {
        val rings = radii.size
        val base = ArrayList<Int>(rings * (sides + 1))
        for (r in 0 until rings) {
            val rad = radii[r]
            val y = cy + heights[r]
            val v = r.toFloat() / (rings - 1).coerceAtLeast(1)
            val prevR = if (r > 0) radii[r - 1] else rad
            val nextR = if (r < rings - 1) radii[r + 1] else rad
            val prevH = if (r > 0) heights[r - 1] else heights[r] - 0.1f
            val nextH = if (r < rings - 1) heights[r + 1] else heights[r] + 0.1f
            val dr = nextR - prevR
            val dh = nextH - prevH
            for (s in 0..sides) {
                val a = (s.toFloat() / sides) * (PI * 2.0).toFloat()
                val ca = cos(a); val sa = sin(a)
                val nx = ca * dh
                val ny = -dr
                val nz = sa * dh
                base.add(vert(cx + ca * rad, y, cz + sa * rad, nx, ny, nz, s.toFloat() / sides, v))
            }
        }
        val row = sides + 1
        for (r in 0 until rings - 1) {
            for (s in 0 until sides) {
                val a = base[r * row + s]
                val b = base[r * row + s + 1]
                val c = base[(r + 1) * row + s + 1]
                val d = base[(r + 1) * row + s]
                quad(a, d, c, b)
            }
        }
    }

    fun addTaperedSpike(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r0: Float, r1: Float, sides: Int = 5
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ux = dx / len; val uy = dy / len; val uz = dz / len
        val refX = if (kotlin.math.abs(uy) < 0.9f) 0f else 1f
        val refY = if (kotlin.math.abs(uy) < 0.9f) 1f else 0f
        val refZ = 0f
        var tx = uy * refZ - uz * refY
        var ty = uz * refX - ux * refZ
        var tz = ux * refY - uy * refX
        val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.001f)
        tx /= tLen; ty /= tLen; tz /= tLen
        val bx = uy * tz - uz * ty
        val by = uz * tx - ux * tz
        val bz = ux * ty - uy * tx

        val ring0 = IntArray(sides + 1)
        val ring1 = IntArray(sides + 1)
        for (s in 0..sides) {
            val a = (s.toFloat() / sides) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            val nx = tx * ca + bx * sa
            val ny = ty * ca + by * sa
            val nz = tz * ca + bz * sa
            ring0[s] = vert(x0 + nx * r0, y0 + ny * r0, z0 + nz * r0, nx, ny, nz, s.toFloat() / sides, 0f)
            ring1[s] = vert(x1 + nx * r1, y1 + ny * r1, z1 + nz * r1, nx, ny, nz, s.toFloat() / sides, 1f)
        }
        for (s in 0 until sides) {
            quad(ring0[s], ring0[s + 1], ring1[s + 1], ring1[s])
        }
    }

    fun addBentTentacle(
        x0: Float, y0: Float, z0: Float,
        mx: Float, my: Float, mz: Float,
        x1: Float, y1: Float, z1: Float,
        rBase: Float, rMid: Float, rTip: Float,
        barbedHook: Boolean = true
    ) {
        addTaperedSpike(x0, y0, z0, mx, my, mz, rBase, rMid, 5)
        addTaperedSpike(mx, my, mz, x1, y1, z1, rMid, rTip, 5)
        if (barbedHook) {
            val dx = x1 - mx
            val dy = y1 - my
            val dz = z1 - mz
            addTaperedSpike(x1, y1, z1, x1 - dx * 0.24f, y1 + kotlin.math.abs(dy) * 0.18f + 0.12f, z1 - dz * 0.24f, rTip * 1.15f, 0.008f, 4)
        }
    }

    fun addMeatHook(cx: Float, cy: Float, cz: Float, scale: Float = 1f, angleY: Float = 0f) {
        val ca = cos(angleY)
        val sa = sin(angleY)
        fun rx(lx: Float, lz: Float) = cx + lx * ca - lz * sa
        fun rz(lx: Float, lz: Float) = cz + lx * sa + lz * ca
        // Rusted chain shaft + curved butcher hook bend
        addTaperedSpike(cx, cy, cz, cx, cy - 0.42f * scale, cz, 0.032f * scale, 0.026f * scale, 4)
        addTaperedSpike(cx, cy - 0.42f * scale, cz, rx(0.14f * scale, 0f), cy - 0.62f * scale, rz(0.14f * scale, 0f), 0.036f * scale, 0.028f * scale, 4)
        addTaperedSpike(rx(0.14f * scale, 0f), cy - 0.62f * scale, rz(0.14f * scale, 0f), rx(0.24f * scale, 0.06f * scale), cy - 0.44f * scale, rz(0.24f * scale, 0.06f * scale), 0.028f * scale, 0.006f * scale, 4)
    }

    fun addTumorNode(cx: Float, cy: Float, cz: Float, r: Float) {
        addLathe(
            floatArrayOf(r * 0.12f, r * 0.88f, r, r * 0.72f, r * 0.12f),
            floatArrayOf(r * 0.72f, r * 0.36f, 0f, -r * 0.38f, -r * 0.68f),
            6, cx = cx, cy = cy, cz = cz
        )
    }

    fun build(): MeshBuffer = MeshBuffer(verts.toFloatArray(), inds.toIntArray())
}

object ProceduralMeshes {

    fun arenaDisc(radius: Float, segments: Int, rings: Int = 20): MeshBuffer {
        val mb = MeshBuilder()
        val ringVerts = Array(rings) { IntArray(segments + 1) }
        val eps = 0.25f
        for (ri in 0 until rings) {
            val t = (ri + 1).toFloat() / rings.toFloat()
            val rad = t * radius
            for (i in 0..segments) {
                val a = (i.toFloat() / segments) * (PI * 2.0).toFloat()
                val ca = cos(a); val sa = sin(a)
                val px = ca * rad
                val pz = sa * rad
                val py = com.example.ember.model.ArenaLayout.groundHeightAt(px, pz)
                val hx = com.example.ember.model.ArenaLayout.groundHeightAt(px + eps, pz) -
                    com.example.ember.model.ArenaLayout.groundHeightAt(px - eps, pz)
                val hz = com.example.ember.model.ArenaLayout.groundHeightAt(px, pz + eps) -
                    com.example.ember.model.ArenaLayout.groundHeightAt(px, pz - eps)
                ringVerts[ri][i] = mb.vert(px, py, pz, -hx, eps * 2f, -hz, px * 0.16f, pz * 0.16f)
            }
        }
        val center = mb.vert(
            0f, com.example.ember.model.ArenaLayout.groundHeightAt(0f, 0f), 0f,
            0f, 1f, 0f, 0f, 0f
        )
        for (i in 0 until segments) {
            mb.tri(center, ringVerts[0][i + 1], ringVerts[0][i])
        }
        for (ri in 0 until rings - 1) {
            for (i in 0 until segments) {
                mb.quad(ringVerts[ri][i], ringVerts[ri][i + 1], ringVerts[ri + 1][i + 1], ringVerts[ri + 1][i])
            }
        }
        val outer = IntArray(segments + 1)
        val skirt = IntArray(segments + 1)
        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            val px = ca * radius
            val pz = sa * radius
            outer[i] = mb.vert(px, 0f, pz, ca, 0.25f, sa, i.toFloat() / segments * 12f, 0f)
            skirt[i] = mb.vert(px * 0.94f, -4.5f, pz * 0.94f, ca, -0.35f, sa, i.toFloat() / segments * 12f, 1f)
        }
        for (i in 0 until segments) {
            mb.quad(outer[i], outer[i + 1], skirt[i + 1], skirt[i])
        }
        return mb.build()
    }

    fun brokenCryptPillar(): MeshBuffer {
        val mb = MeshBuilder()
        mb.addLathe(
            floatArrayOf(1.62f, 1.56f, 1.24f, 1.12f, 1.18f, 0.92f, 0.42f, 0.05f),
            floatArrayOf(-0.2f, 0.75f, 1.15f, 3.8f, 4.4f, 5.2f, 5.75f, 5.95f),
            8
        )
        // Jagged broken stone ribs & bone spikes emerging at fractures
        for (i in 0 until 4) {
            val a = (i / 4f) * (PI * 2.0).toFloat() + 0.4f
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 1.18f, 0.85f, sa * 1.18f, ca * 1.05f, 4.15f + (i % 2) * 0.9f, sa * 1.05f, 0.22f, 0.08f, 4)
        }
        return mb.build()
    }

    fun sarcophagusCover(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy carved stone base + beveled coffin lid + corner iron cramps
        mb.addBox(0f, 0.65f, 0f, 6.4f, 1.3f, 1.95f)
        mb.addBox(0f, 1.48f, 0f, 6.75f, 0.36f, 2.22f)
        mb.addBox(0f, 1.76f, 0f, 5.8f, 0.24f, 1.38f)
        for (sx in -1..1 step 2) {
            for (sz in -1..1 step 2) {
                mb.addTaperedSpike(sx * 2.95f, 1.4f, sz * 0.95f, sx * 3.12f, 2.22f, sz * 1.02f, 0.14f, 0.03f, 4)
            }
        }
        return mb.build()
    }

    fun ironForgeBarrier(): MeshBuffer {
        val mb = MeshBuilder()
        // Riveted blackened iron bastion slab with protruding forge stakes
        mb.addBox(0f, 1.05f, 0f, 6.1f, 2.1f, 1.35f)
        mb.addBox(0f, 2.20f, 0f, 6.3f, 0.28f, 1.55f)
        for (i in -2..2) {
            val ox = i * 1.25f
            mb.addTaperedSpike(ox, 2.18f, 0f, ox, 3.05f + (kotlin.math.abs(i) % 2) * 0.25f, 0f, 0.14f, 0.02f, 4)
            mb.addTaperedSpike(ox, 0.95f, 0.68f, ox, 1.35f, 1.48f, 0.10f, 0.02f, 4)
            mb.addTaperedSpike(ox, 0.95f, -0.68f, ox, 1.35f, -1.48f, 0.10f, 0.02f, 4)
        }
        return mb.build()
    }

    fun bloodMonolith(): MeshBuffer {
        val mb = MeshBuilder()
        mb.addLathe(
            floatArrayOf(1.55f, 1.38f, 1.12f, 0.88f, 0.56f, 0.08f),
            floatArrayOf(-0.45f, 0.8f, 2.9f, 4.6f, 5.8f, 6.55f),
            5
        )
        for (i in 0 until 3) {
            val a = (i / 3f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 1.05f, 0.4f, sa * 1.05f, ca * 1.48f, 2.75f, sa * 1.48f, 0.22f, 0.03f, 4)
        }
        return mb.build()
    }

    fun ossuaryTotem(): MeshBuffer {
        val mb = MeshBuilder()
        // Ritual bone-and-iron totem cage holding a pulsing blood heart
        mb.addLathe(
            floatArrayOf(1.15f, 0.92f, 0.58f, 0.72f, 0.34f, 0.06f),
            floatArrayOf(0f, 0.65f, 2.0f, 2.55f, 3.85f, 4.55f),
            6
        )
        for (i in 0 until 4) {
            val a = (i / 4f) * (PI * 2.0).toFloat() + 0.785f
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.85f, 0.4f, sa * 0.85f, ca * 1.32f, 2.85f, sa * 1.32f, 0.14f, 0.03f, 4)
            mb.addTaperedSpike(ca * 1.25f, 2.8f, sa * 1.25f, ca * 0.38f, 4.15f, sa * 0.38f, 0.10f, 0.02f, 4)
        }
        // Suspended inner skull/core prism
        mb.addLathe(floatArrayOf(0.04f, 0.44f, 0.04f), floatArrayOf(3.55f, 2.95f, 2.35f), 4)
        return mb.build()
    }

    fun brutalistColumn(height: Float, baseR: Float, sides: Int): MeshBuffer {
        val mb = MeshBuilder()
        val radii = floatArrayOf(baseR * 1.38f, baseR * 1.35f, baseR * 0.92f, baseR * 0.85f, baseR * 1.25f, baseR * 1.3f, 0.05f)
        val heights = floatArrayOf(0f, 1.4f, 2.2f, height - 2.6f, height - 1.5f, height, height)
        mb.addLathe(radii, heights, sides)
        return mb.build()
    }

    fun obelisk(height: Float, width: Float): MeshBuffer {
        val mb = MeshBuilder()
        // Stepped brutalist monolith plinth + tapered fluted shaft + sharp crown
        mb.addLathe(
            floatArrayOf(width * 1.65f, width * 1.55f, width * 1.22f, width * 0.94f, width * 0.72f, width * 0.88f, width * 0.58f, 0.06f),
            floatArrayOf(-12f, -2f, 1.5f, 4f, height - 10f, height - 8.2f, height - 7.5f, height),
            4
        )
        // Four soaring gothic buttress ribs around the shaft
        for (i in 0 until 4) {
            val a = (i * 0.5f + 0.25f) * PI.toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * width * 1.38f, -4f, sa * width * 1.38f, ca * width * 0.84f, height * 0.58f, sa * width * 0.84f, 0.42f, 0.14f, 4)
            mb.addTaperedSpike(ca * width * 1.05f, height * 0.62f, sa * width * 1.05f, ca * width * 1.22f, height * 0.84f, sa * width * 1.22f, 0.26f, 0.04f, 4)
        }
        return mb.build()
    }

    fun cathedralArch(span: Float, height: Float, thickness: Float): MeshBuffer {
        val mb = MeshBuilder()
        val segs = 14
        var px = -span * 0.5f
        var py = 0f
        for (i in 1..segs) {
            val t = i.toFloat() / segs
            val x = -span * 0.5f + span * t
            val y = height * sin(t * PI.toFloat()).let { s -> s * 0.88f + s * s * 0.12f }
            mb.addTaperedSpike(px, py, 0f, x, y, 0f, thickness, thickness, 6)
            px = x; py = y
        }
        return mb.build()
    }

    fun banner(width: Float, height: Float, segY: Int): MeshBuffer {
        val mb = MeshBuilder()
        val hw = width * 0.5f
        val rows = ArrayList<Int>((segY + 1) * 2)
        for (r in 0..segY) {
            val v = r.toFloat() / segY
            val taper = if (r == segY) 0.1f else (1f - v * 0.22f)
            val y = -v * height
            rows.add(mb.vert(-hw * taper, y, 0f, 0f, 0f, 1f, 0f, v))
            rows.add(mb.vert(hw * taper, y, 0f, 0f, 0f, 1f, 1f, v))
        }
        for (r in 0 until segY) {
            val a = rows[r * 2]
            val b = rows[r * 2 + 1]
            val c = rows[(r + 1) * 2 + 1]
            val d = rows[(r + 1) * 2]
            mb.quad(a, d, c, b)
            mb.quad(a, b, c, d) // double sided
        }
        return mb.build()
    }

    fun cathedralBell(height: Float, radius: Float): MeshBuffer {
        val mb = MeshBuilder()
        mb.addLathe(
            floatArrayOf(0.08f, radius * 0.34f, radius * 0.52f, radius * 0.66f, radius * 0.92f, radius * 1.15f, radius * 1.0f),
            floatArrayOf(height, height * 0.9f, height * 0.68f, height * 0.42f, height * 0.16f, 0f, -0.15f),
            16
        )
        return mb.build()
    }

    fun enemySquid(): MeshBuffer {
        val mb = MeshBuilder()
        // Scarred blistered cranial mantle + iron collar band
        mb.addLathe(
            floatArrayOf(0.05f, 0.52f, 0.92f, 0.82f, 0.48f, 0.60f, 0.20f),
            floatArrayOf(1.66f, 1.32f, 0.78f, 0.30f, 0.02f, -0.22f, -0.36f),
            10
        )
        // Asymmetrical festering boils & dorsal spine horns
        mb.addTumorNode(-0.42f, 0.94f, -0.25f, 0.26f)
        mb.addTumorNode(0.36f, 0.62f, -0.48f, 0.22f)
        mb.addTaperedSpike(0f, 0.92f, -0.1f, 0f, 2.06f, -0.84f, 0.21f, 0.02f, 4)
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.58f, 0.86f, -0.08f, side * 1.18f, 1.54f, -0.56f, 0.13f, 0.015f, 4)
            mb.addTaperedSpike(side * 0.62f, 0.25f, 0.10f, side * 1.24f, 0.05f, -0.24f, 0.10f, 0.015f, 4)
            // Hooked maw fangs around front slit
            mb.addTaperedSpike(side * 0.22f, 0.16f, 0.48f, side * 0.08f, -0.16f, 0.78f, 0.06f, 0.008f, 4)
            // Dangling rusted butcher hooks from lower mantle
            mb.addMeatHook(side * 0.56f, -0.06f, 0.12f, scale = 0.82f, angleY = side * 0.45f)
        }
        // Swarm of 10 twisting, barbed tentacles (6 primary + 4 inner lashers)
        for (i in 0 until 6) {
            val a = (i.toFloat() / 6f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            val twist = if (i % 2 == 0) 0.28f else -0.28f
            val mx = ca * 0.86f - sa * twist; val mz = sa * 0.86f + ca * twist
            mb.addBentTentacle(ca * 0.36f, 0.04f, sa * 0.36f, mx, -0.74f, mz, ca * 0.48f, -1.68f, sa * 0.48f, 0.15f, 0.09f, 0.02f)
        }
        for (i in 0 until 4) {
            val a = (i.toFloat() / 4f) * (PI * 2.0).toFloat() + 0.42f
            val ca = cos(a); val sa = sin(a)
            mb.addBentTentacle(ca * 0.22f, -0.06f, sa * 0.22f, ca * 0.54f, -0.62f, sa * 0.54f, ca * 0.96f, -1.25f, sa * 0.96f, 0.09f, 0.05f, 0.014f)
        }
        return mb.build()
    }

    fun enemySpider(): MeshBuffer {
        val mb = MeshBuilder()
        // Hunched bone-carapace + armored head plate + bloated segmented abdomen
        mb.addBox(0f, 0.28f, 0.12f, 0.96f, 0.48f, 1.12f)
        mb.addBox(0f, 0.56f, 0.05f, 0.70f, 0.22f, 0.78f)
        mb.addLathe(
            floatArrayOf(0.08f, 0.46f, 0.62f, 0.48f, 0.14f),
            floatArrayOf(0.86f, 0.64f, 0.38f, 0.12f, -0.04f),
            8, cx = 0f, cy = 0f, cz = -0.68f
        )
        mb.addTumorNode(-0.28f, 0.58f, -0.58f, 0.24f)
        mb.addTumorNode(0.28f, 0.54f, -0.78f, 0.22f)
        mb.addTaperedSpike(0f, 0.56f, 0.18f, 0f, 1.28f, -0.44f, 0.32f, 0.025f, 4)
        mb.addTaperedSpike(0f, 0.48f, -0.42f, 0f, 1.04f, -1.24f, 0.22f, 0.02f, 4)
        // Curved mandible pincers, chelicera fangs & 4 pairs of splayed articulated legs
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.24f, 0.22f, 0.64f, side * 0.50f, 0.08f, 1.32f, 0.105f, 0.016f, 4)
            mb.addTaperedSpike(side * 0.50f, 0.08f, 1.32f, side * 0.12f, 0.02f, 1.56f, 0.06f, 0.008f, 4)
            mb.addTaperedSpike(side * 0.14f, 0.32f, 0.66f, side * 0.22f, 0.52f, 0.92f, 0.06f, 0.01f, 4)
            mb.addMeatHook(side * 0.48f, 0.14f, -0.42f, scale = 0.72f, angleY = side * 0.6f)
            for (k in 0..3) {
                val t = k / 3f
                val zRoot = 0.42f - t * 0.96f
                val spreadX = 1.18f + (if (k == 1 || k == 2) 0.24f else 0f)
                val kneeX = side * spreadX
                val kneeY = 0.88f + (if (k == 0) 0.14f else 0f)
                val kneeZ = zRoot * 1.18f + (if (k == 0) 0.28f else if (k == 3) -0.32f else 0f)
                val footX = side * (spreadX + 0.58f)
                val footZ = kneeZ * 1.28f
                mb.addTaperedSpike(side * 0.44f, 0.26f, zRoot, kneeX, kneeY, kneeZ, 0.125f, 0.082f, 4)
                mb.addTaperedSpike(kneeX, kneeY, kneeZ, kneeX + side * 0.18f, kneeY + 0.42f, kneeZ - 0.08f, 0.06f, 0.01f, 4)
                mb.addTaperedSpike(kneeX, kneeY, kneeZ, footX, -0.82f, footZ, 0.082f, 0.022f, 4)
            }
        }
        return mb.build()
    }

    fun enemyOracle(): MeshBuffer {
        val mb = MeshBuilder()
        // Split iron torture spires flanking a scarred skull-cage eye core
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.88f, -0.1f, 0f, side * 1.24f, 1.64f, 0f, 0.36f, 0.03f, 4)
            mb.addTaperedSpike(side * 0.88f, -0.1f, 0f, side * 1.18f, -1.60f, 0f, 0.34f, 0.03f, 4)
            mb.addMeatHook(side * 0.96f, -0.95f, 0.08f, scale = 0.95f, angleY = side * 0.4f)
        }
        mb.addLathe(
            floatArrayOf(0.05f, 0.66f, 0.92f, 0.66f, 0.05f),
            floatArrayOf(1.18f, 0.48f, 0f, -0.48f, -1.18f),
            8
        )
        // Barred iron cage strips across the oracle core + trailing tendrils
        for (k in 0 until 4) {
            val a = k * (PI.toFloat() * 0.5f) + 0.4f
            mb.addTaperedSpike(cos(a) * 0.68f, 0.92f, sin(a) * 0.68f, cos(a) * 0.68f, -0.92f, sin(a) * 0.68f, 0.045f, 0.045f, 4)
            mb.addBentTentacle(cos(a) * 0.38f, -0.78f, sin(a) * 0.38f, cos(a) * 0.82f, -1.48f, sin(a) * 0.82f, cos(a) * 0.55f, -2.18f, sin(a) * 0.55f, 0.09f, 0.05f, 0.015f)
        }
        val segs = 16
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addTaperedSpike(
                cos(a0) * 1.56f, sin(a0) * 1.56f, 0f,
                cos(a1) * 1.56f, sin(a1) * 1.56f, 0f,
                0.092f, 0.092f, 4
            )
            mb.addTaperedSpike(
                cos(a0) * 1.18f, sin(a0) * 0.42f, sin(a0) * 1.18f,
                cos(a1) * 1.18f, sin(a1) * 0.42f, sin(a1) * 1.18f,
                0.055f, 0.055f, 4
            )
            if (i % 4 == 0) {
                mb.addTaperedSpike(
                    cos(a0) * 1.62f, sin(a0) * 1.62f, 0f,
                    cos(a0) * 2.15f, sin(a0) * 2.15f, -0.15f,
                    0.095f, 0.015f, 4
                )
            }
        }
        return mb.build()
    }

    fun fppWeapon(): MeshBuffer {
        val mb = MeshBuilder()
        // Thickened forged gothic relic rifle: heavy iron receiver, thick runic side armor plates, stepped barrel ribs & dual bayonets
        mb.addBox(0f, 0f, 0.04f, 0.22f, 0.22f, 0.66f)
        mb.addBox(0f, 0.135f, -0.08f, 0.135f, 0.068f, 0.74f)
        mb.addBox(0f, 0.015f, -0.49f, 0.125f, 0.135f, 0.50f)
        // Heavy barrel shroud ribs & collared bands
        for (k in 0 until 4) {
            val zOff = -0.20f - k * 0.12f
            mb.addBox(0f, 0.025f, zOff, 0.185f, 0.165f, 0.056f)
        }
        // Thick flanked runic iron armor plates & heavy muzzle crown
        mb.addBox(-0.132f, 0.018f, -0.10f, 0.062f, 0.155f, 0.56f)
        mb.addBox(0.132f, 0.018f, -0.10f, 0.062f, 0.155f, 0.56f)
        mb.addBox(0f, 0.025f, -0.70f, 0.205f, 0.175f, 0.09f)
        // Twin forged bayonet blades & under-barrel relic spine
        mb.addTaperedSpike(-0.125f, 0.015f, -0.18f, -0.155f, -0.02f, -0.94f, 0.054f, 0.012f, 4)
        mb.addTaperedSpike(0.125f, 0.015f, -0.18f, 0.155f, -0.02f, -0.94f, 0.054f, 0.012f, 4)
        mb.addTaperedSpike(0f, -0.085f, -0.12f, 0f, -0.065f, -0.80f, 0.044f, 0.018f, 6)
        // Rear horned iron sight, thick trigger guard & sculpted stock pommel
        mb.addTaperedSpike(-0.075f, 0.145f, 0.16f, -0.112f, 0.245f, 0.21f, 0.032f, 0.008f, 4)
        mb.addTaperedSpike(0.075f, 0.145f, 0.16f, 0.112f, 0.245f, 0.21f, 0.032f, 0.008f, 4)
        mb.addBox(0f, -0.135f, 0.16f, 0.118f, 0.20f, 0.21f)
        mb.addBox(0f, -0.02f, 0.34f, 0.15f, 0.16f, 0.18f)
        return mb.build()
    }

    fun fppWeaponLancer(): MeshBuffer {
        val mb = MeshBuilder()
        // Thickened twin-rail void lance with heavy iron cheek armor & accelerator collars
        mb.addBox(0f, 0f, 0.06f, 0.205f, 0.205f, 0.66f)
        mb.addBox(0f, 0.125f, -0.04f, 0.105f, 0.062f, 0.64f)
        mb.addBox(-0.122f, 0.018f, -0.04f, 0.052f, 0.145f, 0.50f)
        mb.addBox(0.122f, 0.018f, -0.04f, 0.052f, 0.145f, 0.50f)
        mb.addTaperedSpike(-0.102f, 0.022f, -0.06f, -0.066f, 0.022f, -1.26f, 0.062f, 0.014f, 4)
        mb.addTaperedSpike(0.102f, 0.022f, -0.06f, 0.066f, 0.022f, -1.26f, 0.062f, 0.014f, 4)
        mb.addTaperedSpike(0f, -0.052f, -0.14f, 0f, -0.018f, -1.06f, 0.048f, 0.012f, 4)
        for (k in 0 until 3) {
            val zOff = -0.34f - k * 0.24f
            val w = 0.27f - k * 0.032f
            mb.addBox(0f, 0.022f, zOff, w, 0.125f, 0.082f)
        }
        mb.addTaperedSpike(-0.135f, 0.065f, 0.08f, -0.225f, 0.195f, 0.19f, 0.042f, 0.009f, 4)
        mb.addTaperedSpike(0.135f, 0.065f, 0.08f, 0.225f, 0.195f, 0.19f, 0.042f, 0.009f, 4)
        mb.addBox(0f, -0.12f, 0.15f, 0.108f, 0.185f, 0.20f)
        return mb.build()
    }

    fun fppWeaponReaper(): MeshBuffer {
        val mb = MeshBuilder()
        // Ultra-heavy forged twin-barrel scattergun with thick runic side iron & double shrouds
        mb.addBox(0f, 0.01f, 0.05f, 0.32f, 0.24f, 0.60f)
        mb.addBox(-0.095f, 0.062f, -0.36f, 0.135f, 0.135f, 0.58f)
        mb.addBox(0.095f, 0.062f, -0.36f, 0.135f, 0.135f, 0.58f)
        mb.addBox(-0.175f, 0.02f, -0.02f, 0.055f, 0.165f, 0.46f)
        mb.addBox(0.175f, 0.02f, -0.02f, 0.055f, 0.165f, 0.46f)
        mb.addBox(0f, 0.062f, -0.58f, 0.35f, 0.165f, 0.095f)
        mb.addBox(0f, 0.062f, -0.30f, 0.33f, 0.15f, 0.075f)
        mb.addBox(0f, 0.16f, -0.06f, 0.148f, 0.058f, 0.56f)
        mb.addTaperedSpike(-0.155f, -0.04f, -0.14f, -0.22f, -0.125f, -0.82f, 0.062f, 0.012f, 4)
        mb.addTaperedSpike(0.155f, -0.04f, -0.14f, 0.22f, -0.125f, -0.82f, 0.062f, 0.012f, 4)
        mb.addTaperedSpike(0f, 0.165f, -0.54f, 0f, 0.25f, -0.62f, 0.032f, 0.008f, 4)
        mb.addBox(0f, -0.13f, 0.14f, 0.125f, 0.19f, 0.21f)
        return mb.build()
    }

    fun fppWeaponCantor(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy cathedral bell resonator cannon with thick iron runic flanks & flared bronze bell mouth
        mb.addBox(0f, 0f, 0.06f, 0.24f, 0.225f, 0.58f)
        mb.addBox(0f, 0.145f, -0.06f, 0.132f, 0.062f, 0.50f)
        mb.addBox(-0.138f, 0.015f, -0.04f, 0.052f, 0.155f, 0.44f)
        mb.addBox(0.138f, 0.015f, -0.04f, 0.052f, 0.155f, 0.44f)
        mb.addLathe(
            floatArrayOf(0.075f, 0.142f, 0.185f, 0.242f, 0.218f),
            floatArrayOf(-0.16f, -0.32f, -0.48f, -0.62f, -0.67f),
            14
        )
        mb.addTaperedSpike(-0.18f, 0.09f, -0.08f, -0.24f, 0.205f, -0.88f, 0.048f, 0.013f, 4)
        mb.addTaperedSpike(0.18f, 0.09f, -0.08f, 0.24f, 0.205f, -0.88f, 0.048f, 0.013f, 4)
        mb.addTaperedSpike(-0.155f, -0.08f, -0.12f, -0.21f, -0.155f, -0.80f, 0.042f, 0.012f, 4)
        mb.addTaperedSpike(0.155f, -0.08f, -0.12f, 0.21f, -0.155f, -0.80f, 0.042f, 0.012f, 4)
        mb.addBox(0f, -0.12f, 0.15f, 0.115f, 0.185f, 0.20f)
        return mb.build()
    }

    fun enemyCultist(): MeshBuffer {
        val mb = MeshBuilder()
        // Hunched bone-spined fanatical robe + iron head-cage + hooded collar mantle & censer staff
        mb.addLathe(
            floatArrayOf(0.82f, 0.66f, 0.44f, 0.58f, 0.38f, 0.34f, 0.04f),
            floatArrayOf(-1.45f, -0.8f, -0.1f, 0.52f, 0.92f, 1.42f, 1.98f),
            8
        )
        // Hooded mantle overhang & lower stride greaves
        mb.addBox(0f, 0.98f, 0.12f, 0.68f, 0.34f, 0.54f)
        mb.addBox(-0.28f, -0.88f, 0.06f, 0.26f, 0.85f, 0.30f)
        mb.addBox(0.28f, -0.88f, -0.06f, 0.26f, 0.85f, 0.30f)
        // Exposed hunched spinal ribs & iron cage bars around skull
        for (r in 0 until 4) {
            val ry = 0.25f + r * 0.22f
            mb.addTaperedSpike(-0.28f, ry, -0.26f, 0f, ry + 0.12f, -0.54f, 0.055f, 0.025f, 4)
            mb.addTaperedSpike(0.28f, ry, -0.26f, 0f, ry + 0.12f, -0.54f, 0.055f, 0.025f, 4)
        }
        mb.addTaperedSpike(-0.24f, 1.28f, 0f, -0.44f, 2.18f, -0.14f, 0.09f, 0.015f, 4)
        mb.addTaperedSpike(0.24f, 1.28f, 0f, 0.44f, 2.18f, -0.14f, 0.09f, 0.015f, 4)
        // Sacrifice shoulder hooks, off-hand dagger & lower hem tendrils
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.48f, 0.50f, 0f, side * 1.12f, 1.24f, -0.22f, 0.16f, 0.02f, 4)
            mb.addMeatHook(side * 0.88f, 0.94f, -0.15f, scale = 0.92f, angleY = side * 0.5f)
            mb.addBentTentacle(side * 0.42f, -0.68f, 0.18f, side * 0.82f, -1.16f, 0.48f, side * 0.56f, -1.62f, 0.78f, 0.09f, 0.05f, 0.012f)
        }
        mb.addTaperedSpike(-0.56f, 0.35f, 0.15f, -0.68f, 0.05f, 0.86f, 0.08f, 0.014f, 4)
        // Spiked torture censer staff
        mb.addTaperedSpike(0.64f, -0.6f, 0.2f, 0.70f, 1.64f, 0.46f, 0.08f, 0.054f, 5)
        mb.addLathe(
            floatArrayOf(0.02f, 0.34f, 0.02f),
            floatArrayOf(2.12f, 1.70f, 1.28f),
            6, cx = 0.70f, cy = 0f, cz = 0.46f
        )
        mb.addMeatHook(0.70f, 1.32f, 0.46f, scale = 0.80f, angleY = 0.3f)
        val segs = 12
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addTaperedSpike(cos(a0) * 0.80f, 1.20f + sin(a0) * 0.80f, -0.36f, cos(a1) * 0.80f, 1.20f + sin(a1) * 0.80f, -0.36f, 0.06f, 0.06f, 4)
        }
        return mb.build()
    }

    fun enemyWraith(): MeshBuffer {
        val mb = MeshBuilder()
        // Hollow ribcage spectre with iron collar, dangling viscera tendrils & clawed hooks
        mb.addLathe(
            floatArrayOf(0.04f, 0.38f, 0.52f, 0.22f, 0.44f, 0.26f, 0.03f),
            floatArrayOf(1.56f, 1.18f, 0.72f, 0.36f, -0.15f, -0.86f, -1.52f),
            8
        )
        mb.addTaperedSpike(-0.18f, 1.18f, 0.06f, -0.58f, 1.88f, -0.42f, 0.10f, 0.015f, 4)
        mb.addTaperedSpike(0.18f, 1.18f, 0.06f, 0.58f, 1.88f, -0.42f, 0.10f, 0.015f, 4)
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.46f, 0.85f, -0.08f, side * 0.98f, 1.24f, -0.46f, 0.15f, 0.02f, 4)
            mb.addTaperedSpike(side * 0.44f, 0.52f, 0.04f, side * 0.88f, 0.16f, 0.62f, 0.11f, 0.06f, 4)
            mb.addTaperedSpike(side * 0.88f, 0.16f, 0.62f, side * 0.40f, -0.38f, 1.46f, 0.07f, 0.010f, 4)
            mb.addMeatHook(side * 0.66f, 0.24f, -0.12f, scale = 0.88f, angleY = side * 0.8f)
        }
        // 5 writhing spectral gut tendrils below waist
        for (i in 0 until 5) {
            val a = (i / 5f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addBentTentacle(ca * 0.24f, -0.22f, sa * 0.24f, ca * 0.58f, -0.88f, sa * 0.58f, ca * 0.34f, -1.66f, sa * 0.34f, 0.085f, 0.045f, 0.012f)
        }
        return mb.build()
    }

    fun enemyJuggernaut(): MeshBuffer {
        val mb = MeshBuilder()
        // Hulking iron executioner: broad shoulder pauldrons, rib-caged boiler torso, heavy armored greaves & spiked gauntlets
        mb.addBox(0f, 0.58f, 0f, 1.72f, 1.44f, 1.24f)
        mb.addBox(0f, 0.54f, 0.66f, 1.18f, 0.90f, 0.28f)
        mb.addBox(-0.54f, -0.62f, 0.06f, 0.52f, 1.16f, 0.62f)
        mb.addBox(0.54f, -0.62f, -0.06f, 0.52f, 1.16f, 0.62f)
        mb.addLathe(
            floatArrayOf(0.05f, 0.44f, 0.52f, 0.36f),
            floatArrayOf(1.94f, 1.62f, 1.28f, 1.08f),
            8
        )
        // Exposed front rib bars + dorsal tumor lumps
        for (r in 0 until 4) {
            val ry = 0.18f + r * 0.26f
            mb.addTaperedSpike(-0.70f, ry, 0.64f, 0.70f, ry + 0.05f, 0.70f, 0.068f, 0.068f, 4)
        }
        mb.addTumorNode(-0.48f, 1.04f, -0.45f, 0.38f)
        mb.addTumorNode(0.44f, 0.74f, -0.52f, 0.34f)
        for (side in -1..1 step 2) {
            // Massive bolted shoulder pauldron blocks + towering horn spikes
            mb.addBox(side * 1.08f, 1.08f, 0.02f, 0.68f, 0.52f, 0.84f)
            mb.addTaperedSpike(side * 0.86f, 0.96f, 0f, side * 1.76f, 2.24f, -0.24f, 0.38f, 0.045f, 4)
            mb.addTaperedSpike(side * 0.48f, 0.98f, -0.46f, side * 0.76f, 2.40f, -0.84f, 0.18f, 0.04f, 4)
            // Heavy armored battering gauntlets + forearm cleaver spikes
            mb.addBox(side * 1.24f, 0.08f, 0.52f, 0.54f, 1.04f, 0.66f)
            mb.addTaperedSpike(side * 1.24f, -0.28f, 0.62f, side * 1.28f, -1.04f, 1.08f, 0.23f, 0.03f, 4)
            mb.addMeatHook(side * 1.48f, 1.22f, 0.18f, scale = 1.18f, angleY = side * 0.4f)
            mb.addBentTentacle(side * 0.62f, -0.08f, -0.35f, side * 1.18f, -0.48f, -0.68f, side * 0.92f, -1.04f, -0.92f, 0.13f, 0.075f, 0.018f)
        }
        return mb.build()
    }

    fun enemySapper(): MeshBuffer {
        val mb = MeshBuilder()
        // Iron-strapped flesh bomb carrier with pulsing boils, hook claws & umbilical tendrils
        mb.addBox(0f, 0.18f, 0f, 0.94f, 1.26f, 0.64f)
        mb.addLathe(
            floatArrayOf(0.06f, 0.32f, 0.40f, 0.28f, 0.05f),
            floatArrayOf(1.50f, 1.28f, 1.02f, 0.78f, 0.68f),
            8
        )
        mb.addTumorNode(0f, 0.32f, 0.34f, 0.28f)
        mb.addTumorNode(-0.22f, 0.12f, -0.32f, 0.24f)
        mb.addBox(-0.54f, 0.15f, 0.05f, 0.22f, 0.76f, 0.28f)
        mb.addBox(0.54f, 0.15f, 0.05f, 0.22f, 0.76f, 0.28f)
        mb.addBox(-0.36f, -0.55f, 0f, 0.28f, 0.58f, 0.32f)
        mb.addBox(0.36f, -0.55f, 0f, 0.28f, 0.58f, 0.32f)
        for (side in -1..1 step 2) {
            mb.addLathe(
                floatArrayOf(0.05f, 0.22f, 0.24f, 0.12f),
                floatArrayOf(-0.02f, -0.16f, -0.45f, -0.62f),
                6, cx = side * 0.62f, cy = 0.25f, cz = 0.12f
            )
            mb.addTaperedSpike(side * 0.44f, 0.42f, -0.10f, side * 0.66f, 0.94f, -0.32f, 0.12f, 0.02f, 4)
            mb.addBentTentacle(side * 0.46f, 0.12f, -0.22f, side * 0.88f, -0.12f, -0.48f, side * 0.72f, -0.62f, -0.32f, 0.08f, 0.045f, 0.012f)
        }
        return mb.build()
    }

    fun enemyMortar(): MeshBuffer {
        val mb = MeshBuilder()
        // Bloated siege-flesh mound in iron straps, twin dorsal barrels & root tentacles
        mb.addLathe(
            floatArrayOf(0.42f, 0.78f, 0.96f, 0.82f, 0.54f, 0.36f),
            floatArrayOf(-0.82f, -0.58f, -0.20f, 0.28f, 0.72f, 1.05f),
            10
        )
        mb.addTumorNode(-0.48f, 0.12f, 0.56f, 0.32f)
        mb.addTumorNode(0.52f, 0.26f, 0.48f, 0.28f)
        mb.addBox(0f, 0.48f, -0.18f, 0.78f, 0.52f, 0.94f)
        mb.addTaperedSpike(0f, 0.68f, -0.35f, 0f, 1.16f, -1.48f, 0.36f, 0.22f, 8)
        mb.addLathe(
            floatArrayOf(0.22f, 0.30f, 0.26f, 0.18f),
            floatArrayOf(0.72f, 0.90f, 1.16f, 1.38f),
            8, cx = -0.48f, cz = 0.08f
        )
        mb.addLathe(
            floatArrayOf(0.22f, 0.30f, 0.26f, 0.18f),
            floatArrayOf(0.72f, 0.90f, 1.16f, 1.38f),
            8, cx = 0.48f, cz = 0.08f
        )
        for (i in 0 until 6) {
            val a = i * (PI.toFloat() * 2f / 6f)
            val ca = cos(a); val sa = sin(a)
            mb.addBentTentacle(ca * 0.68f, -0.25f, sa * 0.68f, ca * 1.18f, -0.12f, sa * 1.18f, ca * 1.48f, -0.78f, sa * 1.48f, 0.13f, 0.07f, 0.015f)
            if (i % 2 == 0) mb.addMeatHook(ca * 0.82f, 0.32f, sa * 0.82f, scale = 0.85f, angleY = a)
        }
        return mb.build()
    }

    fun enemyRiftweaver(): MeshBuffer {
        val mb = MeshBuilder()
        // Flayed void priest inside jagged bone rib-cage with swarming barbed tentacles & nodules
        mb.addLathe(
            floatArrayOf(0.04f, 0.30f, 0.56f, 0.50f, 0.32f, 0.06f),
            floatArrayOf(1.76f, 1.36f, 0.72f, 0.18f, -0.52f, -1.08f),
            9
        )
        mb.addLathe(
            floatArrayOf(0.05f, 0.32f, 0.40f, 0.02f),
            floatArrayOf(2.12f, 1.84f, 1.53f, 1.32f),
            9
        )
        mb.addTumorNode(0.28f, 0.78f, 0.28f, 0.22f)
        mb.addTumorNode(-0.30f, 0.56f, -0.26f, 0.22f)
        for (i in 0 until 9) {
            val a = i * (PI.toFloat() * 2f / 9f)
            val sx = cos(a); val sz = sin(a)
            mb.addBentTentacle(sx * 0.32f, 0.25f, sz * 0.32f, sx * 1.24f, -0.28f, sz * 1.24f, sx * 1.62f, -1.22f, sz * 1.62f, 0.19f, 0.085f, 0.015f)
            if (i % 3 == 0) mb.addMeatHook(sx * 0.58f, 0.65f, sz * 0.58f, scale = 0.85f, angleY = a)
        }
        return mb.build()
    }

    fun enemyHarpooner(): MeshBuffer {
        val mb = MeshBuilder()
        // Gaunt chain flayer with spinal hooks, hanging meat-hooks & barbed spear-harpoon
        mb.addLathe(
            floatArrayOf(0.05f, 0.36f, 0.46f, 0.28f, 0.05f),
            floatArrayOf(1.82f, 1.48f, 0.86f, 0.18f, -0.84f),
            8
        )
        mb.addBox(0f, 0.48f, 0f, 1.02f, 0.54f, 0.64f)
        mb.addTaperedSpike(0.36f, 0.55f, -0.05f, 0.58f, 1.12f, -0.18f, 0.24f, 0.04f, 5)
        mb.addBox(-0.42f, 0.10f, 0.08f, 0.24f, 0.62f, 0.24f)
        mb.addTaperedSpike(0.20f, 0.30f, -0.22f, 0.08f, 0.12f, -1.16f, 0.13f, 0.038f, 5)
        mb.addTaperedSpike(0.08f, 0.12f, -1.16f, 0f, 0.06f, -1.82f, 0.11f, 0.005f, 5)
        mb.addMeatHook(-0.48f, 0.54f, 0.08f, scale = 0.92f, angleY = -0.4f)
        mb.addMeatHook(0.46f, 0.52f, -0.12f, scale = 0.85f, angleY = 0.4f)
        for (i in 0 until 7) {
            val a = i * 0.58f
            mb.addTaperedSpike(-0.38f + i * 0.12f, 0.78f + sin(a) * 0.08f, 0.30f,
                -0.32f + i * 0.12f, 0.48f + sin(a + 0.5f) * 0.12f, 0.64f, 0.04f, 0.02f, 4)
        }
        return mb.build()
    }

    fun enemyGatekeeper(): MeshBuffer {
        val mb = MeshBuilder()
        // Colossal Iron Reliquary Warden: ribbed cage torso, chained butcher hooks, tumor scars & lower void tentacles
        mb.addBox(0f, 0.62f, 0f, 2.34f, 2.12f, 1.36f)
        mb.addBox(0f, 0.72f, 0.68f, 1.48f, 1.12f, 0.28f)
        mb.addBox(0f, 1.55f, -0.04f, 1.40f, 0.82f, 1.06f)
        mb.addLathe(
            floatArrayOf(0.08f, 0.62f, 0.76f, 0.50f, 0.10f),
            floatArrayOf(2.28f, 2.02f, 1.74f, 1.48f, 1.36f),
            10
        )
        mb.addBox(-0.64f, -0.58f, 0f, 0.74f, 1.20f, 0.88f)
        mb.addBox(0.64f, -0.58f, 0f, 0.74f, 1.20f, 0.88f)
        // Exposed chest cage ribs & pulsing back boils
        for (r in 0 until 4) {
            val ry = 0.22f + r * 0.34f
            mb.addTaperedSpike(-0.88f, ry, 0.72f, 0.88f, ry + 0.08f, 0.78f, 0.08f, 0.08f, 4)
        }
        mb.addTumorNode(-0.68f, 1.22f, -0.68f, 0.48f)
        mb.addTumorNode(0.68f, 0.86f, -0.72f, 0.44f)
        for (side in -1..1 step 2) {
            mb.addBox(side * 1.38f, 0.95f, 0f, 0.86f, 1.28f, 1.34f)
            mb.addTaperedSpike(side * 1.48f, 1.24f, 0f, side * 2.22f, 2.42f, -0.34f, 0.32f, 0.03f, 5)
            mb.addTaperedSpike(side * 0.82f, -0.06f, 0.50f, side * 0.94f, -1.28f, 0.96f, 0.24f, 0.02f, 5)
            mb.addTaperedSpike(side * 1.35f, 0.22f, 0.28f, side * 1.42f, -1.15f, 0.36f, 0.11f, 0.02f, 4)
            mb.addMeatHook(side * 1.82f, 0.68f, 0.36f, scale = 1.35f, angleY = side * 0.5f)
            mb.addMeatHook(side * 1.65f, 0.52f, -0.42f, scale = 1.25f, angleY = side * 0.9f)
            mb.addBentTentacle(side * 0.95f, -0.18f, -0.38f, side * 1.68f, -0.68f, -0.82f, side * 1.28f, -1.42f, -1.15f, 0.18f, 0.095f, 0.022f)
        }
        for (i in 0 until 24) {
            val a0 = i * (PI.toFloat() * 2f / 24f)
            val a1 = (i + 1) * (PI.toFloat() * 2f / 24f)
            mb.addTaperedSpike(cos(a0) * 2.22f, 2.12f + sin(a0) * 2.22f, -0.35f,
                cos(a1) * 2.22f, 2.12f + sin(a1) * 2.22f, -0.35f, 0.14f, 0.14f, 4)
            if (i % 3 == 0) {
                mb.addTaperedSpike(cos(a0) * 2.28f, 2.12f + sin(a0) * 2.28f, -0.35f,
                    cos(a0) * 2.98f, 2.12f + sin(a0) * 2.98f, -0.52f, 0.15f, 0.02f, 4)
            }
        }
        for (i in -2..2) {
            mb.addTaperedSpike(i * 0.28f, 2.38f, 0f, i * 0.50f, 3.45f - kotlin.math.abs(i) * 0.18f, -0.24f, 0.17f, 0.015f, 4)
        }
        return mb.build()
    }

    fun distantSpire(): MeshBuffer {
        val mb = MeshBuilder()
        // Jagged twisted abyssal monolith spire beyond the arena threshold
        mb.addLathe(
            floatArrayOf(2.8f, 2.3f, 1.55f, 1.15f, 0.45f, 0.06f),
            floatArrayOf(-16f, -4f, 8f, 22f, 36f, 52f),
            5
        )
        mb.addTaperedSpike(-1.1f, 6f, 0.4f, -2.6f, 28f, -0.6f, 0.55f, 0.06f, 4)
        mb.addTaperedSpike(1.1f, 10f, -0.4f, 2.4f, 34f, 0.5f, 0.48f, 0.05f, 4)
        return mb.build()
    }

    fun enemyArchon(): MeshBuffer {
        val mb = MeshBuilder()
        // Titanic eldritch abomination: scarred central eye in iron torture cage, boils, dangling hooks & 12 writhing tentacles
        mb.addLathe(
            floatArrayOf(0.08f, 1.02f, 1.62f, 1.22f, 0.48f, 0.08f),
            floatArrayOf(2.06f, 1.26f, 0.0f, -1.10f, -1.92f, -2.28f),
            12
        )
        mb.addTumorNode(-0.92f, 0.85f, -0.65f, 0.42f)
        mb.addTumorNode(0.88f, -0.42f, -0.78f, 0.38f)
        for (i in -2..2) {
            val a = i * 0.34f
            mb.addTaperedSpike(sin(a) * 0.98f, 1.24f, 0f, sin(a) * 1.58f, 2.82f - kotlin.math.abs(i) * 0.28f, -0.22f, 0.20f, 0.02f, 4)
        }
        val segs = 20
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addTaperedSpike(
                cos(a0) * 2.42f, sin(a0) * 2.42f, 0f,
                cos(a1) * 2.42f, sin(a1) * 2.42f, 0f,
                0.15f, 0.15f, 4
            )
            mb.addTaperedSpike(
                cos(a0) * 2.95f, sin(a0) * 0.88f, sin(a0) * 2.72f,
                cos(a1) * 2.95f, sin(a1) * 0.88f, sin(a1) * 2.72f,
                0.11f, 0.11f, 4
            )
            if (i % 5 == 0) {
                mb.addTaperedSpike(
                    cos(a0) * 2.52f, sin(a0) * 2.52f, 0f,
                    cos(a0) * 3.60f, sin(a0) * 3.60f, -0.35f,
                    0.23f, 0.02f, 4
                )
            }
        }
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 1.2f, 0.55f, -0.2f, side * 4.25f, 2.42f, -1.15f, 0.52f, 0.04f, 4)
            mb.addTaperedSpike(side * 1.15f, -0.10f, -0.22f, side * 3.72f, 0.45f, -1.0f, 0.38f, 0.03f, 4)
            mb.addTaperedSpike(side * 1.1f, -0.42f, -0.2f, side * 3.30f, -1.62f, -0.9f, 0.44f, 0.04f, 4)
            mb.addMeatHook(side * 2.85f, -0.35f, -0.75f, scale = 1.45f, angleY = side * 0.5f)
            mb.addMeatHook(side * 1.95f, -1.15f, -0.52f, scale = 1.30f, angleY = side * 0.8f)
        }
        // 12 long writhing barbed tentacles descending downward
        for (i in 0 until 12) {
            val a = (i.toFloat() / 12f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            val mx = ca * (1.75f + (i % 2) * 0.35f); val mz = sa * (1.75f + (i % 2) * 0.35f)
            mb.addBentTentacle(ca * 0.72f, -0.95f, sa * 0.72f, mx, -2.52f, mz, ca * 1.15f, -4.25f, sa * 1.15f, 0.28f, 0.16f, 0.03f)
        }
        return mb.build()
    }

    fun arcanePylon(): MeshBuffer {
        val mb = MeshBuilder()
        mb.addLathe(
            floatArrayOf(1.25f, 0.92f, 0.58f, 0.42f, 0.06f),
            floatArrayOf(0f, 0.8f, 4.2f, 6.2f, 7.6f),
            6
        )
        // Floating sigil crown around top
        mb.addLathe(
            floatArrayOf(0.04f, 0.55f, 0.04f),
            floatArrayOf(9.4f, 8.6f, 7.8f),
            4
        )
        return mb.build()
    }

    fun octahedron(r: Float, h: Float): MeshBuffer {
        val mb = MeshBuilder()
        mb.addLathe(floatArrayOf(0.02f, r, 0.02f), floatArrayOf(h, 0f, -h), 4)
        return mb.build()
    }

    fun sphere(radius: Float, stacks: Int, slices: Int): MeshBuffer {
        val mb = MeshBuilder()
        val radii = FloatArray(stacks + 1)
        val heights = FloatArray(stacks + 1)
        for (i in 0..stacks) {
            val phi = (i.toFloat() / stacks) * PI.toFloat()
            radii[i] = sin(phi) * radius
            heights[i] = cos(phi) * radius
        }
        mb.addLathe(radii, heights, slices)
        return mb.build()
    }

    fun coneOpen(topR: Float, botR: Float, height: Float, seg: Int): MeshBuffer {
        val mb = MeshBuilder()
        mb.addLathe(floatArrayOf(topR, botR), floatArrayOf(height, 0f), seg)
        return mb.build()
    }

    fun pedestal(): MeshBuffer {
        val mb = MeshBuilder()
        mb.addLathe(
            floatArrayOf(2.4f, 2.15f, 1.55f, 1.78f, 1.85f, 0.05f),
            floatArrayOf(-1.6f, -1.2f, -0.5f, -0.18f, 0f, 0f),
            8
        )
        return mb.build()
    }

    fun fullscreenQuad(): MeshBuffer {
        val verts = floatArrayOf(
            -1f, -1f, 0f, 0f, 0f, 1f, 0f, 0f,
            1f, -1f, 0f, 0f, 0f, 1f, 1f, 0f,
            1f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
            -1f, 1f, 0f, 0f, 0f, 1f, 0f, 1f
        )
        val inds = intArrayOf(0, 1, 2, 0, 2, 3)
        return MeshBuffer(verts, inds)
    }

    fun fppWeaponSunburst(): MeshBuffer {
        val mb = MeshBuilder()
        // Thickened solar iron carbine with heavy side plates, crescent shroud blades & radial crown
        mb.addBox(0f, 0.01f, 0.03f, 0.195f, 0.185f, 0.64f)
        mb.addBox(0f, 0.135f, -0.08f, 0.105f, 0.056f, 0.62f)
        mb.addBox(0f, 0.02f, -0.49f, 0.118f, 0.115f, 0.48f)
        mb.addBox(-0.118f, 0.018f, -0.04f, 0.048f, 0.142f, 0.48f)
        mb.addBox(0.118f, 0.018f, -0.04f, 0.048f, 0.142f, 0.48f)
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.112f, 0.048f, -0.06f, side * 0.195f, 0.125f, -0.76f, 0.048f, 0.012f, 4)
            mb.addTaperedSpike(side * 0.112f, -0.02f, -0.10f, side * 0.165f, -0.082f, -0.64f, 0.042f, 0.012f, 4)
        }
        mb.addBox(0f, 0.02f, -0.64f, 0.205f, 0.132f, 0.075f)
        mb.addTaperedSpike(0f, 0.165f, -0.35f, 0f, 0.255f, -0.40f, 0.032f, 0.007f, 4)
        mb.addBox(0f, -0.115f, 0.15f, 0.108f, 0.178f, 0.18f)
        return mb.build()
    }

    fun fppWeaponMortar(): MeshBuffer {
        val mb = MeshBuilder()
        // Massive iron sacrificial mortar cannon with heavy bolted flanks & spiked muzzle collar
        mb.addBox(0f, 0f, 0.05f, 0.295f, 0.265f, 0.60f)
        mb.addBox(-0.175f, 0.015f, 0.01f, 0.078f, 0.182f, 0.46f)
        mb.addBox(0.175f, 0.015f, 0.01f, 0.078f, 0.182f, 0.46f)
        mb.addBox(0f, 0.155f, -0.04f, 0.155f, 0.062f, 0.48f)
        mb.addLathe(
            floatArrayOf(0.112f, 0.168f, 0.182f, 0.222f, 0.158f),
            floatArrayOf(-0.16f, -0.34f, -0.54f, -0.69f, -0.73f),
            12
        )
        for (i in 0 until 6) {
            val a = (i / 6f) * (PI * 2.0).toFloat() + 0.3f
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.185f, sa * 0.185f + 0.02f, -0.42f, ca * 0.265f, sa * 0.265f + 0.02f, -0.84f, 0.054f, 0.012f, 4)
        }
        mb.addBox(0f, -0.145f, 0.15f, 0.138f, 0.195f, 0.20f)
        return mb.build()
    }

    fun fppWeaponBastion(): MeshBuffer {
        val mb = MeshBuilder()
        // Thick warded bastion scepter-gun with armored shield flanks, rune ridge & focus crystal
        mb.addBox(0f, 0f, 0.08f, 0.21f, 0.205f, 0.56f)
        mb.addBox(0f, 0.132f, -0.02f, 0.112f, 0.058f, 0.48f)
        mb.addTaperedSpike(0f, 0.02f, -0.18f, 0f, 0.045f, -0.94f, 0.098f, 0.024f, 6)
        mb.addBox(-0.165f, 0.03f, -0.34f, 0.068f, 0.245f, 0.44f)
        mb.addBox(0.165f, 0.03f, -0.34f, 0.068f, 0.245f, 0.44f)
        mb.addTaperedSpike(-0.165f, 0.135f, -0.54f, -0.19f, 0.175f, -0.80f, 0.042f, 0.011f, 4)
        mb.addTaperedSpike(0.165f, 0.135f, -0.54f, 0.19f, 0.175f, -0.80f, 0.042f, 0.011f, 4)
        mb.addLathe(floatArrayOf(0.014f, 0.105f, 0.014f), floatArrayOf(0.15f, 0.02f, -0.11f), 4, cx = 0f, cy = 0.03f, cz = -0.62f)
        mb.addBox(0f, -0.125f, 0.15f, 0.108f, 0.185f, 0.18f)
        return mb.build()
    }

    fun fppWeaponCoreRing(): MeshBuffer {
        val mb = MeshBuilder()
        // Floating octagonal rune ring + orbiting diamond shards around Z-axis (drawn around barrel)
        val segs = 8
        val r = 0.20f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addTaperedSpike(
                cos(a0) * r, sin(a0) * r, 0f,
                cos(a1) * r, sin(a1) * r, 0f,
                0.016f, 0.016f, 4
            )
            if (i % 2 == 0) {
                mb.addTaperedSpike(
                    cos(a0) * (r + 0.015f), sin(a0) * (r + 0.015f), 0f,
                    cos(a0) * (r + 0.075f), sin(a0) * (r + 0.075f), -0.04f,
                    0.022f, 0.004f, 4
                )
            }
        }
        return mb.build()
    }

    fun fppMuzzleFlare(): MeshBuffer {
        val mb = MeshBuilder()
        // Multi-fin cosmic muzzle flash star-cone pointing -Z from origin
        mb.addTaperedSpike(0f, 0f, 0.02f, 0f, 0f, -0.46f, 0.095f, 0.008f, 6)
        for (i in 0 until 6) {
            val a = (i.toFloat() / 6f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            val wingLen = if (i % 2 == 0) 0.28f else 0.19f
            mb.addTaperedSpike(0f, 0f, 0f, ca * wingLen, sa * wingLen, -0.14f, 0.042f, 0.006f, 4)
        }
        return mb.build()
    }

    fun enemyLeech(): MeshBuffer {
        val mb = MeshBuilder()
        // Swollen blood-tick with lamprey fang-ring, dorsal boils & 6 trailing tendrils
        mb.addBox(0f, 0.18f, 0.08f, 0.62f, 0.36f, 0.98f)
        mb.addBox(0f, 0.22f, -0.45f, 0.42f, 0.28f, 0.54f)
        mb.addTumorNode(-0.14f, 0.38f, -0.10f, 0.22f)
        mb.addTumorNode(0.16f, 0.34f, -0.40f, 0.20f)
        mb.addTaperedSpike(-0.18f, 0.18f, 0.50f, -0.32f, 0.08f, 1.12f, 0.095f, 0.015f, 4)
        mb.addTaperedSpike(0.18f, 0.18f, 0.50f, 0.32f, 0.08f, 1.12f, 0.095f, 0.015f, 4)
        mb.addTaperedSpike(0f, 0.34f, 0.10f, 0f, 0.84f, -0.38f, 0.15f, 0.02f, 4)
        for (i in 0 until 6) {
            val a = (i / 6f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addBentTentacle(ca * 0.22f, 0.10f, -0.58f, ca * 0.48f, -0.12f, -0.95f, ca * 0.34f, -0.38f, -1.32f, 0.07f, 0.04f, 0.01f)
        }
        return mb.build()
    }

    fun enemySeraph(): MeshBuffer {
        val mb = MeshBuilder()
        // Flayed iron seraph with scarred iron-maiden mask, 6 sweeping rib-blade wings & hanging hooks
        mb.addLathe(
            floatArrayOf(0.04f, 0.42f, 0.58f, 0.38f, 0.26f, 0.04f),
            floatArrayOf(1.56f, 1.14f, 0.58f, -0.12f, -0.95f, -1.58f),
            8
        )
        for (side in -1..1 step 2) {
            // Sweeping 3-tier feathered rib wings extending wide for flapping shader animation
            mb.addTaperedSpike(side * 0.36f, 0.72f, -0.05f, side * 2.38f, 1.82f, -0.42f, 0.24f, 0.03f, 4)
            mb.addTaperedSpike(side * 0.36f, 0.48f, -0.05f, side * 2.15f, 0.68f, -0.38f, 0.20f, 0.025f, 4)
            mb.addTaperedSpike(side * 0.32f, 0.18f, -0.05f, side * 1.76f, -0.58f, -0.30f, 0.18f, 0.025f, 4)
            mb.addMeatHook(side * 1.24f, 0.98f, -0.24f, scale = 0.90f, angleY = side * 0.4f)
            mb.addBentTentacle(side * 0.22f, -0.45f, 0f, side * 0.68f, -1.05f, -0.22f, side * 0.42f, -1.78f, 0.18f, 0.09f, 0.045f, 0.012f)
        }
        val segs = 12
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addTaperedSpike(cos(a0) * 0.74f, 1.76f, sin(a0) * 0.74f, cos(a1) * 0.74f, 1.76f, sin(a1) * 0.74f, 0.07f, 0.07f, 4)
        }
        return mb.build()
    }

    fun enemySentinel(): MeshBuffer {
        val mb = MeshBuilder()
        // Iron-caged floating reliquary turret with festering tumor seams & dangling hooks below
        mb.addLathe(
            floatArrayOf(0.08f, 0.94f, 1.08f, 0.88f, 0.10f),
            floatArrayOf(1.42f, 0.88f, 0.0f, -0.84f, -1.38f),
            8
        )
        mb.addTumorNode(0.45f, 0.48f, 0.52f, 0.26f)
        mb.addTumorNode(-0.52f, -0.32f, -0.45f, 0.24f)
        for (i in 0 until 4) {
            val a = (i / 4f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.85f, 0.05f, sa * 0.85f, ca * 1.70f, 0.05f, sa * 1.70f, 0.17f, 0.10f, 6)
            mb.addMeatHook(ca * 0.62f, -0.85f, sa * 0.62f, scale = 0.85f, angleY = a)
            mb.addBentTentacle(ca * 0.35f, -0.95f, sa * 0.35f, ca * 0.72f, -1.55f, sa * 0.72f, ca * 0.42f, -2.08f, sa * 0.42f, 0.09f, 0.05f, 0.014f)
        }
        return mb.build()
    }

    fun miniBossHerald(): MeshBuffer {
        val mb = MeshBuilder()
        // Towering Darkest-Dungeon winged executioner with exposed spine ribs, boils & meat hooks
        mb.addLathe(
            floatArrayOf(0.06f, 0.60f, 0.94f, 0.58f, 0.72f, 0.20f),
            floatArrayOf(2.26f, 1.74f, 0.95f, 0.15f, -1.15f, -1.90f),
            10
        )
        mb.addTumorNode(0.46f, 1.24f, -0.48f, 0.32f)
        mb.addTumorNode(-0.42f, 0.72f, -0.52f, 0.28f)
        for (r in 0 until 4) {
            val ry = 0.35f + r * 0.28f
            mb.addTaperedSpike(-0.56f, ry, 0.52f, 0.56f, ry + 0.05f, 0.60f, 0.06f, 0.06f, 4)
        }
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.35f, 1.78f, 0.05f, side * 0.96f, 2.76f, -0.28f, 0.16f, 0.02f, 4)
            mb.addTaperedSpike(side * 0.68f, 1.18f, -0.1f, side * 2.92f, 2.42f, -0.82f, 0.42f, 0.04f, 4)
            mb.addTaperedSpike(side * 0.66f, 0.72f, -0.12f, side * 2.58f, 0.92f, -0.72f, 0.34f, 0.035f, 4)
            mb.addTaperedSpike(side * 0.62f, 0.35f, -0.1f, side * 2.26f, -0.62f, -0.62f, 0.29f, 0.035f, 4)
            mb.addMeatHook(side * 1.65f, 0.32f, -0.45f, scale = 1.18f, angleY = side * 0.4f)
            mb.addBentTentacle(side * 0.52f, -0.55f, 0.22f, side * 1.15f, -1.25f, 0.48f, side * 0.85f, -1.92f, 0.82f, 0.14f, 0.08f, 0.02f)
        }
        mb.addTaperedSpike(0f, 1.98f, 0f, 0f, 2.96f, -0.18f, 0.15f, 0.015f, 4)
        return mb.build()
    }

    fun miniBossMatriarch(): MeshBuffer {
        val mb = MeshBuilder()
        // Colossal ulcerated broodmother with egg-sac pustules, dangling hooks & belly brood tentacles
        mb.addBox(0f, 0.45f, -0.35f, 1.96f, 1.22f, 2.26f)
        mb.addLathe(
            floatArrayOf(0.10f, 0.84f, 1.06f, 0.62f),
            floatArrayOf(1.78f, 1.20f, 0.56f, 0.05f),
            8, cx = 0f, cy = 0f, cz = 0.68f
        )
        // Multiple bloated brood tumors on abdomen & carapace
        mb.addTumorNode(-0.56f, 0.86f, -0.65f, 0.48f)
        mb.addTumorNode(0.58f, 0.78f, -0.82f, 0.46f)
        mb.addTumorNode(0f, 1.02f, -0.95f, 0.52f)
        for (i in -1..1) {
            mb.addTaperedSpike(i * 0.42f, 0.85f, -0.85f, i * 0.78f, 1.96f, -1.38f, 0.17f, 0.02f, 4)
        }
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.35f, 0.45f, 1.15f, side * 0.62f, 0.25f, 2.15f, 0.20f, 0.03f, 4)
            mb.addMeatHook(side * 0.88f, 0.25f, -0.55f, scale = 1.15f, angleY = side * 0.6f)
            mb.addBentTentacle(side * 0.45f, -0.05f, 0.25f, side * 1.12f, -0.58f, 0.62f, side * 0.78f, -1.05f, 1.12f, 0.13f, 0.07f, 0.018f)
            for (k in -1..2) {
                val zOff = k * 0.52f - 0.15f
                val kx = side * 2.06f
                val ky = 1.36f
                val kz = zOff * 1.18f
                mb.addTaperedSpike(side * 0.75f, 0.45f, zOff, kx, ky, kz, 0.19f, 0.11f, 4)
                mb.addTaperedSpike(kx, ky, kz, kx + side * 0.24f, ky + 0.44f, kz - 0.1f, 0.085f, 0.015f, 4)
                mb.addTaperedSpike(kx, ky, kz, side * 2.66f, -1.08f, zOff * 1.42f, 0.11f, 0.03f, 4)
            }
        }
        return mb.build()
    }

    fun miniBossInquisitor(): MeshBuffer {
        val mb = MeshBuilder()
        // Tall gaunt Void Inquisitor in barred torture cage with horned iron mitre, twin censers & void crozier
        mb.addLathe(
            floatArrayOf(1.06f, 0.90f, 0.68f, 0.82f, 0.58f, 0.48f, 0.06f),
            floatArrayOf(-1.85f, -1.0f, -0.1f, 0.68f, 1.32f, 1.98f, 2.86f),
            10
        )
        // Crowned inquisitor spikes & spinal cage collar
        for (i in -1..1) {
            mb.addTaperedSpike(i * 0.26f, 1.82f, 0f, i * 0.62f, 3.24f, -0.16f, 0.16f, 0.02f, 4)
        }
        for (side in -1..1 step 2) {
            mb.addBox(side * 0.82f, 0.86f, 0f, 0.50f, 0.42f, 0.60f)
            mb.addTaperedSpike(side * 0.72f, 0.76f, 0f, side * 1.78f, 1.94f, -0.24f, 0.26f, 0.03f, 4)
            mb.addMeatHook(side * 1.24f, 1.26f, -0.12f, scale = 1.15f, angleY = side * 0.5f)
            mb.addBentTentacle(side * 0.62f, -0.68f, 0.15f, side * 1.18f, -1.32f, 0.52f, side * 0.84f, -1.96f, 0.86f, 0.13f, 0.075f, 0.018f)
        }
        // Left-hand chained torture censer + right-hand void crozier
        mb.addTaperedSpike(-0.88f, 0.45f, 0.25f, -1.08f, -0.35f, 0.78f, 0.06f, 0.04f, 4)
        mb.addLathe(floatArrayOf(0.03f, 0.30f, 0.03f), floatArrayOf(-0.18f, -0.50f, -0.82f), 6, cx = -1.08f, cy = 0f, cz = 0.78f)
        mb.addTaperedSpike(0.92f, -0.9f, 0.25f, 1.02f, 2.52f, 0.48f, 0.11f, 0.06f, 6)
        mb.addLathe(floatArrayOf(0.03f, 0.38f, 0.03f), floatArrayOf(2.96f, 2.54f, 2.12f), 6, cx = 1.02f, cy = 0f, cz = 0.48f)
        val segs = 16
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addTaperedSpike(cos(a0) * 1.28f, 1.98f + sin(a0) * 1.28f, -0.45f, cos(a1) * 1.28f, 1.98f + sin(a1) * 1.28f, -0.45f, 0.07f, 0.07f, 4)
        }
        return mb.build()
    }

    fun fppWeaponStormGlaive(): MeshBuffer {
        val mb = MeshBuilder()
        // Thickened storm conductor glaive-gun with heavy runic side plates & reinforced fork blades
        mb.addBox(0f, 0f, 0.06f, 0.21f, 0.205f, 0.64f)
        mb.addBox(0f, 0.13f, -0.04f, 0.11f, 0.058f, 0.56f)
        mb.addBox(-0.122f, 0.018f, -0.04f, 0.050f, 0.145f, 0.48f)
        mb.addBox(0.122f, 0.018f, -0.04f, 0.050f, 0.145f, 0.48f)
        mb.addLathe(floatArrayOf(0.108f, 0.138f, 0.095f, 0.138f, 0.108f), floatArrayOf(-0.20f, -0.34f, -0.48f, -0.62f, -0.76f), 8)
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.13f, 0.02f, -0.18f, side * 0.185f, 0.065f, -1.18f, 0.055f, 0.012f, 4)
            mb.addTaperedSpike(side * 0.12f, -0.02f, -0.14f, side * 0.215f, -0.095f, -0.70f, 0.044f, 0.010f, 4)
        }
        mb.addBox(0f, -0.12f, 0.15f, 0.108f, 0.185f, 0.19f)
        return mb.build()
    }

    fun fppWeaponAshCenser(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy iron cathedral censer-cannon with bolted cheek guards & thick ember cage bars
        mb.addBox(0f, 0f, 0.06f, 0.265f, 0.245f, 0.60f)
        mb.addBox(-0.152f, 0.015f, 0.02f, 0.060f, 0.165f, 0.44f)
        mb.addBox(0.152f, 0.015f, 0.02f, 0.060f, 0.165f, 0.44f)
        mb.addBox(0f, 0.145f, -0.02f, 0.135f, 0.058f, 0.46f)
        mb.addLathe(floatArrayOf(0.085f, 0.205f, 0.242f, 0.185f, 0.108f), floatArrayOf(-0.18f, -0.34f, -0.50f, -0.68f, -0.79f), 8)
        for (i in 0 until 4) {
            val a = (i / 4f) * (PI * 2.0).toFloat() + 0.785f
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.19f, sa * 0.19f + 0.02f, -0.22f, ca * 0.245f, sa * 0.245f + 0.02f, -0.86f, 0.046f, 0.012f, 4)
        }
        mb.addTaperedSpike(0f, 0.165f, -0.10f, 0f, 0.285f, -0.26f, 0.038f, 0.010f, 4)
        mb.addBox(0f, -0.13f, 0.15f, 0.122f, 0.19f, 0.20f)
        return mb.build()
    }

    fun fppWeaponEclipseScythe(): MeshBuffer {
        val mb = MeshBuilder()
        // Thickened forged iron gun-scythe: heavy octagonal barrel, thick runic side bolsters, collar rings & brutal curved blade
        mb.addBox(0f, 0.015f, 0.10f, 0.175f, 0.175f, 0.50f)
        mb.addTaperedSpike(0f, 0.015f, 0.44f, 0f, 0.025f, -0.20f, 0.102f, 0.082f, 8)
        mb.addTaperedSpike(0f, 0.025f, -0.16f, 0f, 0.035f, -0.82f, 0.072f, 0.052f, 8)
        // Heavy riveted iron collar rings along barrel
        for (rz in floatArrayOf(0.18f, -0.04f, -0.24f, -0.46f, -0.68f)) {
            mb.addTaperedSpike(0f, 0.025f, rz + 0.038f, 0f, 0.025f, rz - 0.038f, 0.098f, 0.098f, 8)
        }
        // Thick runic iron cheek plates & cross-guard bolsters
        mb.addBox(-0.105f, 0.02f, 0.02f, 0.048f, 0.135f, 0.42f)
        mb.addBox(0.105f, 0.02f, 0.02f, 0.048f, 0.135f, 0.42f)
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.072f, 0.02f, 0.16f, side * 0.115f, 0.035f, -0.26f, 0.042f, 0.025f, 5)
            mb.addTaperedSpike(side * 0.062f, 0.035f, -0.22f, side * 0.165f, 0.095f, -0.36f, 0.038f, 0.012f, 4)
        }
        // Sweeping heavy multi-segment scythe blade curving forward & across the muzzle
        val pts = arrayOf(
            floatArrayOf(0.04f, 0.045f, -0.44f, 0.058f),
            floatArrayOf(0.18f, 0.10f, -0.62f, 0.052f),
            floatArrayOf(0.26f, 0.145f, -0.86f, 0.044f),
            floatArrayOf(0.13f, 0.15f, -1.06f, 0.034f),
            floatArrayOf(-0.15f, 0.11f, -1.18f, 0.020f),
            floatArrayOf(-0.36f, 0.055f, -1.10f, 0.006f)
        )
        for (k in 0 until pts.size - 1) {
            val a = pts[k]; val b = pts[k + 1]
            mb.addTaperedSpike(a[0], a[1], a[2], b[0], b[1], b[2], a[3], b[3], 4)
        }
        // Thick under-spine blade & weighted pommel spike
        mb.addTaperedSpike(-0.025f, -0.025f, -0.18f, -0.115f, -0.105f, -0.68f, 0.040f, 0.010f, 4)
        mb.addTaperedSpike(0f, -0.01f, 0.44f, 0f, -0.045f, 0.62f, 0.072f, 0.012f, 6)
        // Heavy wrapped pistol grip
        mb.addTaperedSpike(0f, -0.045f, 0.14f, 0f, -0.21f, 0.23f, 0.068f, 0.056f, 6)
        return mb.build()
    }

    fun fppWeaponTriggerHammer(): MeshBuffer {
        val mb = MeshBuilder()
        // Articulated heavy forged iron trigger + top notched hammer/striker + axle pin
        mb.addBox(0f, -0.055f, 0.058f, 0.155f, 0.034f, 0.034f)
        // Curved trigger blade below receiver
        mb.addTaperedSpike(0f, -0.062f, 0.052f, 0f, -0.145f, 0.036f, 0.026f, 0.020f, 4)
        mb.addTaperedSpike(0f, -0.145f, 0.036f, 0f, -0.182f, 0.086f, 0.020f, 0.009f, 4)
        // Upper forged notched hammer & striker spur
        mb.addBox(0f, 0.125f, 0.15f, 0.085f, 0.085f, 0.11f)
        mb.addTaperedSpike(0f, 0.155f, 0.16f, 0f, 0.255f, 0.275f, 0.040f, 0.011f, 4)
        mb.addTaperedSpike(0f, 0.225f, 0.235f, 0f, 0.285f, 0.195f, 0.026f, 0.008f, 4)
        return mb.build()
    }

    fun fppWeaponBoltCarrier(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy blackened-iron blowback bolt carrier riding over upper breech rail
        mb.addBox(0f, 0.150f, -0.03f, 0.168f, 0.068f, 0.28f)
        // Twin beveled charging handle lugs on both sides of the bolt carrier
        mb.addTaperedSpike(-0.075f, 0.152f, -0.01f, -0.155f, 0.168f, 0.045f, 0.032f, 0.016f, 4)
        mb.addTaperedSpike(0.075f, 0.152f, -0.01f, 0.155f, 0.168f, 0.045f, 0.032f, 0.016f, 4)
        // Serrated recoil ribs & rear extractor crown
        for (r in 0 until 3) {
            val rz = 0.04f - r * 0.055f
            mb.addBox(0f, 0.186f, rz, 0.145f, 0.020f, 0.022f)
        }
        return mb.build()
    }

    fun fppWeaponChamberCore(): MeshBuffer {
        val mb = MeshBuilder()
        // Molten glowing breech chamber block uncovered when the bolt carrier blows back
        mb.addBox(0f, 0.118f, -0.06f, 0.118f, 0.054f, 0.16f)
        mb.addTaperedSpike(0f, 0.132f, -0.09f, 0f, 0.156f, 0.01f, 0.045f, 0.018f, 6)
        return mb.build()
    }

    fun fppWeaponGauntlet(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy dark-leather & riveted blackened-iron forearm/hand gripping pistol grip & stock
        mb.addTaperedSpike(0.035f, -0.22f, 0.22f, 0.17f, -0.48f, 0.62f, 0.088f, 0.118f, 6)
        // Wrist armored iron cuff plate
        mb.addBox(0.085f, -0.26f, 0.34f, 0.185f, 0.145f, 0.13f)
        // Dorsal iron knuckle guard wrapping the grip
        mb.addBox(0.045f, -0.145f, 0.165f, 0.165f, 0.115f, 0.155f)
        // Three lower armored fingers clenched around the lower grip
        for (k in 0 until 3) {
            val fy = -0.158f - k * 0.036f
            mb.addTaperedSpike(0.072f, fy, 0.165f, -0.025f, fy - 0.008f, 0.118f, 0.021f, 0.016f, 5)
        }
        // Armored iron thumb clamping the right side of the receiver
        mb.addTaperedSpike(0.082f, -0.075f, 0.195f, 0.105f, -0.012f, 0.115f, 0.028f, 0.020f, 5)
        mb.addTaperedSpike(0.105f, -0.012f, 0.115f, 0.088f, 0.022f, 0.042f, 0.020f, 0.014f, 5)
        return mb.build()
    }

    fun fppWeaponTriggerFinger(): MeshBuffer {
        val mb = MeshBuilder()
        // Articulated armored index finger reaching from right knuckle to the trigger blade
        mb.addTaperedSpike(0.068f, -0.082f, 0.135f, 0.056f, -0.105f, 0.068f, 0.024f, 0.019f, 5)
        // Knuckle rivet guard & curved fingertip resting cleanly against trigger face
        mb.addBox(0.056f, -0.102f, 0.072f, 0.042f, 0.032f, 0.036f)
        mb.addTaperedSpike(0.056f, -0.105f, 0.068f, 0.004f, -0.125f, 0.046f, 0.019f, 0.013f, 5)
        return mb.build()
    }

    fun projectileBolt(): MeshBuffer {
        val mb = MeshBuilder()
        // Razor-tipped elongated lance bolt pointing along -Z
        mb.addTaperedSpike(0f, 0f, 0.42f, 0f, 0f, -0.95f, 0.18f, 0.018f, 4)
        mb.addTaperedSpike(0f, 0f, 0.42f, 0f, 0f, 0.92f, 0.18f, 0.012f, 4)
        // Swept tail stabilizer fins
        mb.addTaperedSpike(-0.08f, 0f, 0.22f, -0.34f, 0f, 0.68f, 0.06f, 0.01f, 4)
        mb.addTaperedSpike(0.08f, 0f, 0.22f, 0.34f, 0f, 0.68f, 0.06f, 0.01f, 4)
        return mb.build()
    }

    fun projectileCrescent(): MeshBuffer {
        val mb = MeshBuilder()
        // Wide glowing energy crescent pointing along -Z
        mb.addTaperedSpike(0f, 0f, -0.46f, -1.15f, 0f, 0.36f, 0.22f, 0.025f, 4)
        mb.addTaperedSpike(0f, 0f, -0.46f, 1.15f, 0f, 0.36f, 0.22f, 0.025f, 4)
        mb.addTaperedSpike(0f, 0f, -0.46f, 0f, 0.26f, 0.18f, 0.14f, 0.02f, 4)
        mb.addTaperedSpike(0f, 0f, -0.46f, 0f, -0.26f, 0.18f, 0.14f, 0.02f, 4)
        return mb.build()
    }

    fun sparkShard(): MeshBuffer {
        val mb = MeshBuilder()
        // Thin jagged velocity-stretched spark streak along -Z
        mb.addTaperedSpike(0f, 0f, 0.35f, 0f, 0f, -1.25f, 0.09f, 0.008f, 4)
        mb.addTaperedSpike(0f, 0f, 0.35f, 0f, 0f, 0.85f, 0.09f, 0.008f, 4)
        return mb.build()
    }

    fun roguelikeShrine(): MeshBuffer {
        val mb = MeshBuilder()
        // Gothic altar plinth + floating diamond prism
        mb.addLathe(
            floatArrayOf(1.15f, 0.95f, 0.55f, 0.78f, 0.12f),
            floatArrayOf(0f, 0.45f, 1.25f, 1.55f, 1.62f),
            6
        )
        mb.addLathe(
            floatArrayOf(0.03f, 0.52f, 0.03f),
            floatArrayOf(3.05f, 2.38f, 1.72f),
            4
        )
        return mb.build()
    }

    fun enemyCinderMite(): MeshBuffer {
        val mb = MeshBuilder()
        // Compact blistering ember beetle with glowing dorsal sac & 6 needle legs
        mb.addLathe(
            floatArrayOf(0.04f, 0.36f, 0.48f, 0.34f, 0.06f),
            floatArrayOf(0.56f, 0.38f, 0.16f, -0.04f, -0.18f),
            8
        )
        mb.addTumorNode(0f, 0.36f, -0.18f, 0.28f)
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.16f, 0.20f, 0.28f, side * 0.34f, 0.30f, 0.62f, 0.045f, 0.01f, 4)
            for (k in -1..1) {
                val zOff = k * 0.22f
                mb.addTaperedSpike(side * 0.32f, 0.10f, zOff, side * 0.62f, 0.26f, zOff, 0.045f, 0.025f, 4)
                mb.addTaperedSpike(side * 0.62f, 0.26f, zOff, side * 0.72f, -0.26f, zOff * 1.15f, 0.025f, 0.008f, 4)
            }
        }
        return mb.build()
    }

    fun enemyAshMarksman(): MeshBuffer {
        val mb = MeshBuilder()
        // Tall gaunt skeletal cathedral sniper holding an elongated bone rail-crossbow along +Z
        mb.addLathe(
            floatArrayOf(0.46f, 0.34f, 0.22f, 0.36f, 0.28f, 0.18f, 0.04f),
            floatArrayOf(-1.45f, -0.55f, 0.25f, 0.95f, 1.48f, 1.92f, 2.24f),
            8
        )
        // Crowned skull & jagged bone collar
        mb.addTaperedSpike(-0.24f, 1.38f, -0.04f, -0.54f, 1.92f, -0.24f, 0.09f, 0.015f, 4)
        mb.addTaperedSpike(0.24f, 1.38f, -0.04f, 0.54f, 1.92f, -0.24f, 0.09f, 0.015f, 4)
        // Long bone rail-crossbow aimed forward (+Z)
        mb.addBox(0.32f, 1.05f, 0.65f, 0.16f, 0.18f, 1.75f)
        mb.addTaperedSpike(0.32f, 1.05f, 0.95f, 0.92f, 1.15f, 0.58f, 0.07f, 0.015f, 4)
        mb.addTaperedSpike(0.32f, 1.05f, 0.95f, -0.28f, 1.15f, 0.58f, 0.07f, 0.015f, 4)
        mb.addTaperedSpike(0.32f, 1.05f, 1.45f, 0.32f, 1.05f, 2.10f, 0.055f, 0.008f, 4)
        return mb.build()
    }

    fun enemyIronPhalanx(): MeshBuffer {
        val mb = MeshBuilder()
        // Wide armored bastion bruiser carrying a riveted iron tower shield on +Z and towering halberd crest
        mb.addBox(0f, 0.32f, -0.15f, 1.62f, 1.88f, 1.08f)
        mb.addBox(-0.46f, -0.82f, -0.08f, 0.48f, 0.95f, 0.56f)
        mb.addBox(0.46f, -0.82f, -0.22f, 0.48f, 0.95f, 0.56f)
        mb.addLathe(
            floatArrayOf(0.06f, 0.54f, 0.60f, 0.44f, 0.18f),
            floatArrayOf(1.96f, 1.58f, 1.26f, 0.98f, 0.88f),
            8, cx = 0f, cy = 0f, cz = -0.10f
        )
        // Massive frontal tower shield slab with iron spikes & top battlements
        mb.addBox(0f, 0.42f, 0.80f, 2.24f, 2.52f, 0.28f)
        mb.addBox(0f, 0.42f, 0.96f, 0.34f, 2.26f, 0.16f)
        mb.addBox(0f, 0.42f, 0.96f, 1.98f, 0.32f, 0.16f)
        // Right-shoulder towering executioner halberd crest
        mb.addTaperedSpike(0.98f, -0.45f, 0.15f, 1.06f, 2.55f, 0.42f, 0.08f, 0.045f, 5)
        mb.addTaperedSpike(1.04f, 1.75f, 0.36f, 1.54f, 2.15f, 0.86f, 0.22f, 0.02f, 4)
        for (sx in -1..1 step 2) {
            mb.addTaperedSpike(sx * 0.80f, 1.48f, 0.86f, sx * 1.02f, 2.04f, 1.22f, 0.14f, 0.02f, 4)
            mb.addTaperedSpike(sx * 0.84f, 0.25f, 0.94f, sx * 0.98f, 0.25f, 1.44f, 0.12f, 0.02f, 4)
            mb.addTaperedSpike(sx * 0.94f, 0.94f, -0.18f, sx * 1.48f, 1.78f, -0.34f, 0.22f, 0.03f, 4)
        }
        return mb.build()
    }

    fun enemyPlagueCenser(): MeshBuffer {
        val mb = MeshBuilder()
        // Floating hunched alchemist cloaked around a dripping glowing cauldron-censer
        mb.addLathe(
            floatArrayOf(0.84f, 0.68f, 0.52f, 0.74f, 0.44f, 0.08f),
            floatArrayOf(-1.25f, -0.45f, 0.35f, 0.95f, 1.48f, 1.88f),
            8
        )
        // Suspended dripping cauldron-censer in front
        mb.addLathe(
            floatArrayOf(0.18f, 0.54f, 0.62f, 0.46f, 0.10f),
            floatArrayOf(0.75f, 0.48f, 0.12f, -0.25f, -0.48f),
            8, cx = 0f, cy = 0f, cz = 0.78f
        )
        mb.addTumorNode(-0.46f, 0.65f, -0.25f, 0.30f)
        mb.addTumorNode(0.42f, 0.25f, -0.35f, 0.26f)
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.46f, 1.15f, 0.05f, side * 0.78f, 1.55f, 0.62f, 0.10f, 0.02f, 4)
            mb.addMeatHook(side * 0.54f, -0.45f, 0.15f, scale = 0.9f, angleY = side * 0.4f)
        }
        return mb.build()
    }

    fun miniBossExecutioner(): MeshBuffer {
        val mb = MeshBuilder()
        // Towering twin-scythe cathedral executioner with iron cage crown, striding greaves & colossal crescent blades
        mb.addLathe(
            floatArrayOf(1.22f, 0.98f, 0.76f, 0.98f, 0.60f, 0.46f, 0.08f),
            floatArrayOf(-1.75f, -0.85f, 0.05f, 0.88f, 1.56f, 2.14f, 2.66f),
            10
        )
        mb.addBox(-0.56f, -1.05f, 0.10f, 0.52f, 1.10f, 0.60f)
        mb.addBox(0.56f, -1.05f, -0.10f, 0.52f, 1.10f, 0.60f)
        mb.addTumorNode(0.55f, 0.92f, -0.48f, 0.36f)
        mb.addTaperedSpike(0f, 2.18f, 0.08f, 0f, 3.12f, -0.10f, 0.18f, 0.02f, 4)
        for (side in -1..1 step 2) {
            // Massive shoulder pauldrons & iron cage horns
            mb.addBox(side * 1.06f, 1.16f, 0f, 0.72f, 0.56f, 0.82f)
            mb.addTaperedSpike(side * 1.02f, 1.38f, 0f, side * 1.62f, 2.38f, -0.26f, 0.24f, 0.025f, 4)
            // Twin sweeping executioner scythe arms reaching forward
            mb.addTaperedSpike(side * 1.10f, 0.74f, 0.15f, side * 1.54f, 0.44f, 1.32f, 0.15f, 0.085f, 5)
            mb.addTaperedSpike(side * 1.54f, 0.44f, 1.32f, side * 0.42f, 0.12f, 2.28f, 0.17f, 0.015f, 4)
            mb.addTaperedSpike(side * 1.54f, 0.44f, 1.32f, side * 1.98f, -0.62f, 0.90f, 0.15f, 0.015f, 4)
            mb.addMeatHook(side * 0.88f, -0.35f, -0.22f, scale = 1.22f, angleY = side * 0.55f)
        }
        return mb.build()
    }

    fun fppWeaponImpale(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy iron cathedral harpoon cannon with twin anchor flukes & chain drum
        mb.addBox(0f, 0f, 0.05f, 0.23f, 0.21f, 0.68f)
        mb.addLathe(floatArrayOf(0.11f, 0.16f, 0.16f, 0.11f), floatArrayOf(0.08f, -0.02f, -0.18f, -0.28f), 8)
        mb.addTaperedSpike(0f, 0.02f, -0.16f, 0f, 0.02f, -1.16f, 0.072f, 0.018f, 6)
        for (side in -1..1 step 2) {
            mb.addBox(side * 0.128f, 0.01f, -0.08f, 0.048f, 0.145f, 0.56f)
            mb.addTaperedSpike(side * 0.09f, 0.02f, -0.58f, side * 0.24f, 0.05f, -0.92f, 0.044f, 0.012f, 4)
        }
        mb.addBox(0f, -0.12f, 0.16f, 0.11f, 0.19f, 0.20f)
        return mb.build()
    }

    fun fppWeaponRimeConduit(): MeshBuffer {
        val mb = MeshBuilder()
        // Runic frost-crystal reliquary with suspended diamond prism & 4 cryo prongs
        mb.addBox(0f, 0f, 0.08f, 0.20f, 0.19f, 0.58f)
        mb.addLathe(floatArrayOf(0.03f, 0.135f, 0.03f), floatArrayOf(-0.26f, -0.52f, -0.80f), 6)
        for (i in 0 until 4) {
            val a = (i / 4f) * (PI * 2.0).toFloat() + 0.785f
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.12f, sa * 0.12f + 0.02f, -0.16f, ca * 0.18f, sa * 0.18f + 0.02f, -0.92f, 0.042f, 0.010f, 4)
        }
        mb.addBox(0f, -0.11f, 0.16f, 0.10f, 0.18f, 0.19f)
        return mb.build()
    }

    fun fppWeaponPrismSplitter(): MeshBuffer {
        val mb = MeshBuilder()
        // Wide golden-iron prism emitter with twin angled mirror lenses
        mb.addBox(0f, 0f, 0.06f, 0.22f, 0.18f, 0.62f)
        mb.addBox(0f, 0.115f, -0.05f, 0.12f, 0.055f, 0.52f)
        for (side in -1..1 step 2) {
            mb.addTaperedSpike(side * 0.11f, 0.01f, -0.12f, side * 0.25f, 0.08f, -0.78f, 0.065f, 0.018f, 4)
            mb.addTaperedSpike(side * 0.11f, -0.03f, -0.12f, side * 0.22f, -0.08f, -0.70f, 0.052f, 0.015f, 4)
        }
        mb.addLathe(floatArrayOf(0.02f, 0.115f, 0.02f), floatArrayOf(-0.34f, -0.52f, -0.70f), 8)
        mb.addBox(0f, -0.11f, 0.16f, 0.105f, 0.18f, 0.19f)
        return mb.build()
    }

    fun fppWeaponPenanceRipper(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy industrial ripper launcher holding a protruding serrated obsidian sawblade
        mb.addBox(0f, 0f, 0.08f, 0.24f, 0.22f, 0.60f)
        mb.addBox(-0.14f, 0.02f, -0.18f, 0.055f, 0.15f, 0.66f)
        mb.addBox(0.14f, 0.02f, -0.18f, 0.055f, 0.15f, 0.66f)
        // Exposed central saw disc in front of the muzzle fork
        mb.addLathe(floatArrayOf(0.22f, 0.22f, 0.08f), floatArrayOf(0.025f, -0.025f, -0.04f), 10, cx = 0f, cy = 0.02f, cz = -0.56f)
        for (i in 0 until 6) {
            val a = (i / 6f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(0f, 0.02f + sa * 0.18f, -0.56f + ca * 0.18f, 0f, 0.02f + sa * 0.30f, -0.56f + ca * 0.30f, 0.036f, 0.008f, 4)
        }
        mb.addBox(0f, -0.12f, 0.16f, 0.115f, 0.19f, 0.20f)
        return mb.build()
    }

    fun projectileLanceNeedle(): MeshBuffer {
        val mb = MeshBuilder()
        // Ultra-sharp elongated needle spear pointing along -Z
        mb.addTaperedSpike(0f, 0f, 0.55f, 0f, 0f, -1.65f, 0.12f, 0.012f, 6)
        mb.addTaperedSpike(0f, 0f, 0.55f, 0f, 0f, 1.05f, 0.12f, 0.010f, 6)
        return mb.build()
    }

    fun projectileSawblade(): MeshBuffer {
        val mb = MeshBuilder()
        // Flat spinning saw disc in XZ plane with 8 jagged teeth
        mb.addLathe(
            floatArrayOf(0.18f, 0.72f, 0.72f, 0.18f),
            floatArrayOf(0.12f, 0.06f, -0.06f, -0.12f),
            12
        )
        for (i in 0 until 8) {
            val a = (i / 8f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.62f, 0f, sa * 0.62f, ca * 1.12f, 0f, sa * 1.12f, 0.12f, 0.02f, 4)
        }
        return mb.build()
    }

    fun projectileMortarShell(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy ribbed cauldron shell / mortar warhead
        mb.addLathe(
            floatArrayOf(0.06f, 0.52f, 0.72f, 0.58f, 0.26f, 0.05f),
            floatArrayOf(0.76f, 0.42f, 0f, -0.45f, -0.78f, -0.92f),
            8
        )
        for (i in 0 until 4) {
            val a = (i / 4f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.55f, 0f, sa * 0.55f, ca * 0.92f, 0.28f, sa * 0.92f, 0.12f, 0.02f, 4)
        }
        return mb.build()
    }

    fun projectileHarpoonBolt(): MeshBuffer {
        val mb = MeshBuilder()
        // Heavy iron barbed harpoon pointing along -Z
        mb.addTaperedSpike(0f, 0f, 0.85f, 0f, 0f, -1.20f, 0.13f, 0.025f, 5)
        mb.addTaperedSpike(0f, 0f, -0.72f, -0.46f, 0f, -0.22f, 0.11f, 0.015f, 4)
        mb.addTaperedSpike(0f, 0f, -0.72f, 0.46f, 0f, -0.22f, 0.11f, 0.015f, 4)
        return mb.build()
    }

    fun projectileFrostCrystal(): MeshBuffer {
        val mb = MeshBuilder()
        // Sharp 6-sided double crystal icicle with side shards
        mb.addLathe(
            floatArrayOf(0.03f, 0.42f, 0.48f, 0.03f),
            floatArrayOf(0.95f, 0.22f, -0.22f, -0.95f),
            6
        )
        mb.addTaperedSpike(-0.22f, 0f, 0f, -0.68f, 0.26f, 0.22f, 0.11f, 0.015f, 4)
        mb.addTaperedSpike(0.22f, 0f, 0f, 0.68f, -0.26f, 0.22f, 0.11f, 0.015f, 4)
        return mb.build()
    }

    fun projectilePrismOrb(): MeshBuffer {
        val mb = MeshBuilder()
        // Faceted glowing prism core ringed by 4 floating crystal fins
        mb.addLathe(floatArrayOf(0.03f, 0.52f, 0.03f), floatArrayOf(0.68f, 0f, -0.68f), 6)
        for (i in 0 until 4) {
            val a = (i / 4f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.42f, 0f, sa * 0.42f, ca * 0.88f, 0f, sa * 0.88f, 0.10f, 0.015f, 4)
        }
        return mb.build()
    }

    fun reliquaryUrn(): MeshBuffer {
        val mb = MeshBuilder()
        // Volatile blood-ember clay & iron cathedral urn standing on basalt
        mb.addLathe(
            floatArrayOf(0.42f, 0.52f, 0.88f, 0.82f, 0.40f, 0.56f, 0.28f),
            floatArrayOf(0f, 0.35f, 0.92f, 1.55f, 2.02f, 2.25f, 2.38f),
            10
        )
        for (i in 0 until 4) {
            val a = (i / 4f) * (PI * 2.0).toFloat()
            val ca = cos(a); val sa = sin(a)
            mb.addTaperedSpike(ca * 0.72f, 1.35f, sa * 0.72f, ca * 0.96f, 1.98f, sa * 0.96f, 0.09f, 0.02f, 4)
        }
        return mb.build()
    }

    fun impactRing(): MeshBuffer {
        val mb = MeshBuilder()
        // Octagonal flat expanding ring for crisp hit shockwaves & cryo/void rings
        val segs = 12
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addTaperedSpike(cos(a0), 0f, sin(a0), cos(a1), 0f, sin(a1), 0.10f, 0.10f, 4)
        }
        return mb.build()
    }
}
