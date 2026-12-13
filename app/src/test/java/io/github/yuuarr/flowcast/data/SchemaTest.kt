package io.github.yuuarr.flowcast.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The exported schema is what future migrations are tested against; it must be committed. */
class SchemaTest {
    @Test
    fun schema_v1_exported() {
        assertTrue(File("schemas/io.github.yuuarr.flowcast.data.FlowcastDatabase/1.json").isFile)
        assertTrue(File("schemas/io.github.yuuarr.flowcast.data.FlowcastDatabase/2.json").isFile)
        assertTrue(File("schemas/io.github.yuuarr.flowcast.data.FlowcastDatabase/3.json").isFile)
    }
}
