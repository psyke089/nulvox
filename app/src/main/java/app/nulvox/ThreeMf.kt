package app.nulvox

import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.ext.DefaultHandler2

private val identity = floatArrayOf(1f,0f,0f, 0f,1f,0f, 0f,0f,1f, 0f,0f,0f)
private val whitespace = Regex("\\s+")

// 3MF stores three basis vectors followed by a translation.
private fun compose(parent: FloatArray, local: FloatArray) = FloatArray(12) {
    val axis = it % 3
    val start = it - axis
    parent[axis] * local[start] + parent[axis+3] * local[start+1] +
        parent[axis+6] * local[start+2] + if (start == 9) parent[axis+9] else 0f
}

private fun path(name: String) = name.trimStart('/').lowercase()
private fun Attributes.attr(key: String) = getValue("", key)
private fun Attributes.int(key: String) = requireNotNull(attr(key)).toInt()

private class Instance(a: Attributes) {
    val id = a.int("objectid")
    val file = (0 until a.length).find { a.getLocalName(it) == "path" }?.let { path(a.getValue(it)) }
    val number = a.attr("partnumber")
    val matrix = a.attr("transform")?.let { text ->
        val values = text.trim().split(whitespace)
        require(values.size == 12)
        FloatArray(12) { values[it].toFloat().also { n -> require(n.isFinite()) } }
    } ?: identity
}

private class Resource(a: Attributes) {
    val name = a.attr("name") ?: a.attr("partnumber")
    val components = mutableListOf<Instance>()
    private val group = a.attr("pid")?.toInt()
    private val index = a.attr("pindex")?.toInt() ?: 0
    private var vertices = FloatArray(96)
    private var faces = IntArray(192)
    private var nv = 0
    private var nf = 0

    fun vertex(a: Attributes) {
        if (nv == vertices.size) vertices = vertices.copyOf(nv * 2)
        vertices[nv++] = a.attr("x").toFloat()
        vertices[nv++] = a.attr("y").toFloat()
        vertices[nv++] = a.attr("z").toFloat()
    }

    fun face(a: Attributes, palettes: Map<Int, List<Int>>) {
        if (nf == faces.size) faces = faces.copyOf(nf * 2)
        val palette = palettes[a.attr("pid")?.toInt() ?: group]
        val first = a.attr("p1")?.toInt() ?: index
        faces[nf++] = a.int("v1")
        faces[nf++] = a.int("v2")
        faces[nf++] = a.int("v3")
        faces[nf++] = palette?.get(first) ?: DEFAULT_COLOR
        faces[nf++] = palette?.get(a.attr("p2")?.toInt() ?: first) ?: DEFAULT_COLOR
        faces[nf++] = palette?.get(a.attr("p3")?.toInt() ?: first) ?: DEFAULT_COLOR
    }

    fun emit(mesh: MeshBuilder, matrix: FloatArray) {
        require(nf > 0)
        val points = FloatArray(9)
        for (f in 0 until nf step 6) {
            for (v in 0..2) {
                val id = faces[f+v]
                require(id in 0 until nv / 3)
                for (i in 0..2) {
                    points[3*v+i] = matrix[i]*vertices[id*3] + matrix[i+3]*vertices[id*3+1] +
                        matrix[i+6]*vertices[id*3+2] + matrix[i+9]
                }
            }
            mesh.triangle(points, faces[f+3], faces[f+4], faces[f+5])
        }
    }
}

private class Document : DefaultHandler2() {
    val objects = mutableMapOf<Int, Resource>()
    val items = mutableListOf<Instance>()
    var target: String? = null
    private var current: Resource? = null
    private val palettes = mutableMapOf<Int, List<Int>>()
    private var colors = mutableListOf<Int>()
    private var depth = 0

    override fun startDTD(name: String?, publicId: String?, systemId: String?) {
        throw IllegalArgumentException()
    }

    override fun startElement(uri: String, local: String, qName: String, a: Attributes) {
        if (++depth > 64) throw ModelLimit()
        when (local) {
            "Relationship" -> if (a.attr("Type")?.endsWith("/3dmodel") == true) {
                target = path(a.attr("Target"))
            }
            "object" -> {
                if (objects.size >= MAX_PARTS) throw ModelLimit()
                current = Resource(a).also { require(objects.put(a.int("id"), it) == null) }
            }
            "vertex" -> requireNotNull(current).vertex(a)
            "triangle" -> requireNotNull(current).face(a, palettes)
            "component" -> requireNotNull(current).components.add(Instance(a))
            "item" -> items.add(Instance(a))
            "basematerials", "colorgroup" -> {
                colors = mutableListOf()
                palettes[a.int("id")] = colors
            }
            "base", "color" -> {
                val raw = a.attr("displaycolor") ?: a.attr("color")
                require(raw.startsWith("#") && raw.length in setOf(7, 9))
                colors.add(raw.substring(1, 7).toInt(16))
            }
        }
    }

    override fun endElement(uri: String, local: String, qName: String) {
        if (local == "object") current = null
        depth--
    }
}

internal fun read3mf(input: InputStream): Model {
    val docs = mutableMapOf<String, Document>()
    var main: String? = null
    val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = true }
    ZipInputStream(input).use { zip ->
        val stream = LimitedStream(zip, 256 shl 20)
        val scratch = ByteArray(16384)
        var entries = 0
        while (true) {
            val file = path(zip.nextEntry?.name ?: break)
            if (++entries > 8192) throw ModelLimit()
            if (file.endsWith(".model") || file == "_rels/.rels") {
                val doc = Document()
                val reader = factory.newSAXParser().xmlReader
                reader.contentHandler = doc
                reader.errorHandler = doc
                reader.setProperty("http://xml.org/sax/properties/lexical-handler", doc)
                reader.setEntityResolver { _, _ -> throw IllegalArgumentException() }
                reader.parse(InputSource(stream))
                if (file == "_rels/.rels") main = doc.target
                else require(docs.put(file, doc) == null)
            }
            while (stream.read(scratch) >= 0) { /* count unparsed data too */ }
        }
    }
    val root = docs[main ?: "3d/3dmodel.model"] ?: throw UnsupportedModel()
    val mesh = MeshBuilder()
    val active = mutableSetOf<Resource>()
    var expanded = 0
    fun visit(doc: Document, item: Instance, parent: FloatArray, prefix: String) {
        if (++expanded > MAX_PARTS * 4 || active.size >= 64) throw ModelLimit()
        val file = item.file?.let { docs.getValue(it) } ?: doc
        val resource = file.objects.getValue(item.id)
        require(active.add(resource))
        val label = (item.number ?: resource.name)?.trim().orEmpty().ifEmpty { "#${item.id}" }
        val name = (prefix + label).takeLast(256)
        val matrix = compose(parent, item.matrix)
        if (resource.components.isEmpty()) {
            mesh.start(name)
            resource.emit(mesh, matrix)
        } else {
            for (child in resource.components) visit(file, child, matrix, "$name / ")
        }
        active.remove(resource)
    }
    for (item in root.items) visit(root, item, identity, "")
    return mesh.build()
}
