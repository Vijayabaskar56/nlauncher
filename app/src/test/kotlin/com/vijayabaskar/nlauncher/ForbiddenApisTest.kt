package com.vijayabaskar.nlauncher

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps calls that bypass Kotlin's and Android's guarantees out of every module and its tests: building
 * an object without its constructor, or reading and writing private fields. A test that cannot
 * build an Android type on the plain JVM runs under Robolectric instead.
 *
 * Runs in the gate (`testDebugUnitTest`), so a forbidden call fails the build wherever it lands.
 */
class ForbiddenApisTest {
    private val forbidden = mapOf(
        "sun.misc." + "Unsafe" to "builds objects without their constructor; use Robolectric or a real instance",
        "jdk.internal.misc." + "Unsafe" to "builds objects without their constructor; use Robolectric or a real instance",
        "allocate" + "Instance(" to "skips the constructor and its checks; build a real instance",
        "objectField" + "Offset(" to "writes fields behind the type's back; build a real instance",
        "isAccessible" + " = true" to "opens private members; test through the public API",
        "setAccessible" + "(true)" to "opens private members; test through the public API",
        "getDeclared" + "Field(" to "reads private fields; test through the public API",
    )

    @Test
    fun noSourceUsesAForbiddenApi() {
        // Unit tests run with the app module's directory as the working directory; the other
        // modules sit beside it.
        val modules = listOf(".", "../sdk", "../ui", "../ui/catalog", "../apps/notes")
        val roots = modules
            .flatMap { module -> listOf("src/main", "src/test", "src/androidTest").map { source -> File(module, source) } }
            .filter(File::isDirectory)
        assertTrue("no source roots found from ${File(".").absolutePath}", roots.isNotEmpty())

        val violations = roots
            .flatMap { root -> root.walkTopDown().filter { file -> file.isFile && file.extension in setOf("kt", "java") } }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    forbidden.entries.firstOrNull { (call, _) -> call in line }
                        ?.let { (call, why) -> "${file.path}:${index + 1}: $call — $why" }
                }
            }

        assertTrue("Forbidden APIs found:\n" + violations.joinToString("\n"), violations.isEmpty())
    }

    /**
     * On Android `\d` also matches other scripts' digits, which `toDouble` refuses: typing "١٠ min"
     * closed the launcher. On this JVM `\d` is ASCII only, so no test that runs a pattern can see it.
     */
    @Test
    fun patternsNameTheirDigits() {
        val violations = listOf("src/main", "../sdk/src/main", "../ui/src/main", "../apps/notes/src/main").asSequence()
            .flatMap { root -> File(root).walkTopDown() }
            .filter { file -> file.extension == "kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    val code = line.trimStart()
                    val isComment = code.startsWith("*") || code.startsWith("/*") || code.startsWith("//")
                    if (!isComment && "\\d" in code) "${file.path}:${index + 1}" else null
                }
            }
            .toList()

        assertTrue("Write [0-9] instead of \\d:\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}
