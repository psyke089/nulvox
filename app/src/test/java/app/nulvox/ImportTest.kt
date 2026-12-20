package app.nulvox

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class ImportTest {
    private fun load(bytes: ByteArray) = readModel(bytes.inputStream()) { error("Unexpected STEP") }!!

    private val triangle = """
        solid Case
          facet normal 0 0 1
            outer loop
              vertex -1 0 0
              vertex 1 0 0
              vertex 0 2e0 0
            endloop
          endfacet
        endsolid Case
    """.trimIndent()

    @Test fun asciiSolidsPreserveNamesAndBounds() {
        val model = load((triangle + "\n" + triangle.replace("Case", "Gear")).toByteArray())
        assertEquals(listOf("Case", "Gear"), model.parts.map { it.name })
        assertArrayEquals(floatArrayOf(0f, 1f, 0f), model.center, 0f)
        assertEquals(1.4142f, model.radius, .001f)
    }

    @Test fun binaryEvenWhenHeaderStartsWithSolid() {
        val data = ByteBuffer.allocate(134).order(ByteOrder.LITTLE_ENDIAN)
        data.put("solid".toByteArray())
        data.putInt(80, 1)
        data.putFloat(108, 4f)
        data.putFloat(124, 6f)
        val model = load(data.array())
        assertArrayEquals(floatArrayOf(2f, 3f, 0f), model.center, 0f)
        assertEquals(3 * STRIDE, model.parts.single().buffers.single().limit())
        assertThrows(Exception::class.java) { load(data.array().copyOf(128)) }
    }

    @Test fun rejectsBadInputs() {
        for (text in listOf("nonsense", "solid broken", triangle.replace("2e0", "NaN"),
            triangle.replace("endloop", ""), triangle.replace("2e0", "0"))) {
            assertThrows(Exception::class.java) { load(text.toByteArray()) }
        }
        assertThrows(ModelLimit::class.java) { LimitedStream(ByteArray(5).inputStream(), 4).readBytes() }
    }

    @Test fun stepDispatchedWithoutChangingBytes() {
        val file = "ISO-10303-21;\nHEADER;".toByteArray()
        var received: StepData? = null
        assertNull(readModel(file.inputStream()) { received = it })
        assertArrayEquals(file, received!!.bytes)
    }

    private fun archive(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((file, content) in entries) {
                zip.putNextEntry(ZipEntry(file))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private val component = """
        <model><resources>
          <basematerials id="10"><base displaycolor="#AB1234FF"/></basematerials>
          <object id="1" name="Pin" pid="10" pindex="0">
            <mesh><vertices>
              <vertex x="0" y="0" z="0"/><vertex x="2" y="0" z="0"/><vertex x="0" y="2" z="0"/>
            </vertices><triangles><triangle v1="0" v2="1" v3="2"/></triangles></mesh>
          </object>
        </resources><build/></model>
    """.trimIndent()

    @Test fun resolves3mfRelationshipsInstancesTransformsAndColors() {
        val root = """
            <model xmlns:p="http://schemas.microsoft.com/3dmanufacturing/production/2015/06">
              <resources><object id="2" name="Set"><components>
                <component objectid="1" p:path="/3D/pin.model" transform="1 0 0 0 1 0 0 0 1 3 0 0"/>
              </components></object></resources>
              <build>
                <item objectid="2" transform="0 1 0 -1 0 0 0 0 1 10 0 0"/>
                <item objectid="2"/>
              </build>
            </model>
        """
        val model = load(archive("3D/pin.model" to component, "3D/root.model" to root,
            "_rels/.rels" to """<Relationships><Relationship Type="x/3dmodel" Target="/3D/root.model"/></Relationships>"""))
        assertEquals(2, model.parts.size)
        val first = model.parts.first()
        assertEquals("Set / Pin", first.name)
        first.visible = false
        assertTrue(model.parts.last().visible)
        val buffer = first.buffers.single()
        assertEquals(10f, buffer.getFloat(0), 0f)
        assertEquals(3f, buffer.getFloat(4), 0f)
        assertEquals(0xAB, buffer.get(16).toInt() and 255)
        assertEquals(0x34, buffer.get(18).toInt())
    }

    @Test fun rejectsCyclesMissingReferencesAndDoctypes() {
        val cyclic = """<model><resources><object id="1"><components><component objectid="1"/></components></object></resources><build><item objectid="1"/></build></model>"""
        val valid = component.replace("<build/>", """<build><item objectid="1"/></build>""")
        for (xml in listOf(cyclic, cyclic.replace("component objectid=\"1", "component objectid=\"2"),
            "<!DOCTYPE model>$valid", valid.replace("v3=\"2", "v3=\"9"))) {
            assertThrows(Exception::class.java) { load(archive("3D/3dmodel.model" to xml)) }
        }
    }

    @Test fun pinchKeepsPointUnderMovingFingers() {
        val camera = Camera().pinch(.2f, 0f, .3f, .1f, 2f)
        assertEquals(2f, camera.zoom, 0f)
        assertEquals(-.1f, camera.x, .0001f)
        assertEquals(.1f, camera.y, .0001f)
    }
}
