package app.nulvox

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

internal const val DEFAULT_COLOR = 0xC8E1F7
internal const val STRIDE = 20
internal const val MAX_PARTS = 4096
internal class ModelLimit : Exception()

internal class Part(val name: String, val buffers: List<ByteBuffer>) {
    @Volatile var visible = true
}

internal class Model(val parts: List<Part>, val center: FloatArray, val radius: Float)

// Keep CPU data for GL context recreation. Chunked direct buffers avoid a second
// full copy of the mesh when the number of faces isn't known in advance.
internal class MeshBuilder {
    private val parts = mutableListOf<Part>()
    private val low = FloatArray(3) { Float.POSITIVE_INFINITY }
    private val high = FloatArray(3) { Float.NEGATIVE_INFINITY }
    private val budget = minOf(Runtime.getRuntime().maxMemory() / 3, 96L shl 20)
    private var allocated = 0L
    private var name = ""
    private var buffers = mutableListOf<ByteBuffer>()
    private var blockSize = 64

    fun start(label: String) {
        finishPart()
        name = label.trim().take(256).ifBlank { "Mesh ${parts.size + 1}" }
    }

    private fun finishPart() {
        if (buffers.isEmpty()) return
        if (parts.size >= MAX_PARTS) throw ModelLimit()
        buffers.forEach { it.flip() }
        parts += Part(name, buffers)
        buffers = mutableListOf()
        blockSize = 64
    }

    fun triangle(p: FloatArray, color: Int = DEFAULT_COLOR, second: Int = color, third: Int = color) {
        for (i in 0..8) require(p[i].isFinite() && kotlin.math.abs(p[i]) <= 1e15f)
        val a = p[3].toDouble() - p[0]
        val b = p[4].toDouble() - p[1]
        val c = p[5].toDouble() - p[2]
        val d = p[6].toDouble() - p[0]
        val e = p[7].toDouble() - p[1]
        val f = p[8].toDouble() - p[2]
        val x = b * f - c * e
        val y = c * d - a * f
        val z = a * e - b * d
        val length = sqrt(x*x + y*y + z*z)
        if (length == 0.0) return
        val nx = (127 * x / length).toInt().toByte()
        val ny = (127 * y / length).toInt().toByte()
        val nz = (127 * z / length).toInt().toByte()
        if (buffers.lastOrNull()?.hasRemaining() != true) {
            val size = blockSize * 3 * STRIDE
            allocated += size
            if (allocated > budget) throw ModelLimit()
            buffers += ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
            blockSize = minOf(blockSize * 2, 8192)
        }
        val buffer = buffers.last()
        for (v in 0..2) {
            for (i in 0..2) {
                val value = p[3 * v + i]
                low[i] = minOf(low[i], value)
                high[i] = maxOf(high[i], value)
                buffer.putFloat(value)
            }
            val rgb = when (v) { 0 -> color; 1 -> second; else -> third }
            buffer.put(nx).put(ny).put(nz).put(0)
            buffer.put((rgb shr 16).toByte()).put((rgb shr 8).toByte()).put(rgb.toByte()).put(-1)
        }
    }

    fun build(): Model {
        finishPart()
        require(parts.isNotEmpty())
        val center = FloatArray(3) { (low[it] + high[it]) / 2 }
        // A sphere around the actual vertices keeps even sparse models large.
        var maxSquared = 0.0
        for (part in parts) for (buffer in part.buffers) {
            for (offset in 0 until buffer.limit() step STRIDE) {
                val x = buffer.getFloat(offset).toDouble() - center[0]
                val y = buffer.getFloat(offset + 4).toDouble() - center[1]
                val z = buffer.getFloat(offset + 8).toDouble() - center[2]
                maxSquared = maxOf(maxSquared, x*x + y*y + z*z)
            }
        }
        val radius = sqrt(maxSquared).toFloat()
        require(radius > 1e-20f)
        return Model(parts, center, radius)
    }
}
