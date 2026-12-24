package io.github.caffelatte23.coranto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** ktlint・detekt・Android Lint では見つけられない、このアプリだけの決まりを確かめる */
class ConventionsTest {
    private val sources = File("src/main/kotlin").walk().filter { it.extension == "kt" }.toList()

    @Test
    fun colorsAreWrittenOnlyInTheme() {
        assertTrue(sources.isNotEmpty())
        val literal = Regex("""\bColor\(\s*(0x|red\b|\d)|"#[0-9A-Fa-f]{6,8}"""")
        assertEquals(emptyList<String>(), violations(literal) { "theme" !in it.path.split(File.separatorChar) })
    }

    @Test
    fun screenTextIsInStringsXml() {
        assertEquals(emptyList<String>(), violations(Regex(""""[^"]*[ぁ-んァ-ヶ一-龠][^"]*"""")) { true })
    }

    private fun violations(
        pattern: Regex,
        target: (File) -> Boolean,
    ): List<String> =
        sources.filter(target).flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                val code = line.substringBefore("//")
                val isComment = code.trimStart().let { it.startsWith("*") || it.startsWith("/*") }
                "${file.path}:${index + 1}".takeIf { !isComment && pattern.containsMatchIn(code) }
            }
        }
}
