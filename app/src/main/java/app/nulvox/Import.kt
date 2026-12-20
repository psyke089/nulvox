package app.nulvox

import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal class StepData(val bytes: ByteArray)
internal class UnsupportedModel : Exception()

// Inspect the contents because many document providers report only octet-stream.
internal fun readModel(source: InputStream, step: (StepData) -> Unit): Model? {
    val input = source.buffered(65536)
    input.mark(1024)
    val header = ByteArray(512)
    var size = 0
    while (size < header.size) {
        val n = input.read(header, size, header.size - size)
        if (n < 0) break
        size += n
    }
    input.reset()
    val prefix = String(header, 0, size, Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
    if (prefix.startsWith("PK\u0003\u0004")) return read3mf(input)
    if (prefix.startsWith("ISO-10303-21;", true)) {
        step(StepData(LimitedStream(input, 32 shl 20).readBytes()))
        return null
    }
    val count = if (size >= 84) ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).getInt(80) else 0
    val mesh = MeshBuilder()
    if (prefix.startsWith("solid", true) && '\u0000' !in prefix) {
        readAscii(input, mesh)
    } else {
        if (count !in 1..5_000_000) throw UnsupportedModel()
        mesh.start("STL")
        val bytes = ByteArray(84)
        val data = java.io.DataInputStream(input)
        data.readFully(bytes)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val p = FloatArray(9)
        repeat(count) {
            data.readFully(bytes, 0, 50)
            for (i in 0..8) p[i] = buffer.getFloat(12 + 4 * i)
            mesh.triangle(p)
        }
        require(input.read() == -1)
    }
    return mesh.build()
}

private fun readAscii(input: BufferedInputStream, mesh: MeshBuilder) {
    val reader = LimitedStream(input, 384 shl 20).bufferedReader()
    val line = StringBuilder()
    fun next(): String? {
        line.setLength(0)
        while (true) {
            val ch = reader.read()
            if (ch == -1 || ch == 10 || ch == 13) {
                if (line.isNotEmpty()) return line.toString().trimEnd()
                if (ch == -1) return null
            } else if (line.isNotEmpty() || (!ch.toChar().isWhitespace() && ch != 0xfeff)) {
                if (line.length >= 4096) throw ModelLimit()
                line.append(ch.toChar())
            }
        }
    }
    val p = FloatArray(9)
    val space = Regex("\\s+")
    while (true) {
        val solid = next() ?: return
        require(solid.substringBefore(' ').substringBefore('\t').equals("solid", true))
        mesh.start(solid.drop(5).trim().ifEmpty { "STL" })
        while (true) {
            val facet = requireNotNull(next())
            if (facet.startsWith("endsolid", true)) break
            val normal = facet.split(space)
            require(normal.size == 5 && normal[0].equals("facet", true) && normal[1].equals("normal", true))
            for (i in 2..4) require(normal[i].toFloat().isFinite())
            require(next()?.replace(space, " ").equals("outer loop", true))
            for (v in 0..2) {
                val vertex = requireNotNull(next()).split(space)
                require(vertex.size == 4 && vertex[0].equals("vertex", true))
                for (i in 0..2) p[3*v+i] = vertex[i+1].toFloat()
            }
            require(next().equals("endloop", true) && next().equals("endfacet", true))
            mesh.triangle(p)
        }
    }
}

// Also used across all entries of a 3MF archive, including skipped metadata.
internal class LimitedStream(private val source: InputStream, private var left: Int) : InputStream() {
    override fun read(): Int = source.read().also { if (it >= 0 && --left < 0) throw ModelLimit() }
    override fun read(b: ByteArray, off: Int, len: Int): Int = source.read(b, off, len).also {
        if (it > 0) {
            left -= it
            if (left < 0) throw ModelLimit()
        }
    }
}
