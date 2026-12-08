package io.github.yuuarr.flowcast

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every CI build must be signed with the same committed key, otherwise a new APK
 * cannot be installed over the old one without uninstalling (which deletes the data).
 */
class SigningConfigTest {
    private val buildFile = File("build.gradle.kts").readText()

    @Test
    fun signing_uses_committed_keystore() {
        assertTrue(File("flowcast-debug.keystore").isFile)
        assertTrue(buildFile.contains("file(\"flowcast-debug.keystore\")"))
        val debugBlock = Regex("""getByName\("debug"\)\s*\{[^}]*signingConfig\s*=\s*signingConfigs\.getByName\("flowcast"\)""")
        val releaseBlock = Regex("""getByName\("release"\)\s*\{[^}]*signingConfig\s*=\s*signingConfigs\.getByName\("flowcast"\)""")
        assertTrue("debug build must use the committed key", debugBlock.containsMatchIn(buildFile))
        assertTrue("release build must use the committed key", releaseBlock.containsMatchIn(buildFile))
    }
}
