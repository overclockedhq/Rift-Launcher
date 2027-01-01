package com.overclocked.launcher

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * JVM class files cannot load a method with more than 255 argument slots.
 * This guard fails earlier, at 200, so a Compose lambda cannot ship close
 * to that limit again.
 */
class JvmParameterLimitTest {
    @Test
    fun noCompiledMethodExceeds200ParameterSlots() {
        val roots = listOf(
            File("build/tmp/kotlin-classes/debug"),
            File("app/build/tmp/kotlin-classes/debug"),
            File("../overlay-core/build/tmp/kotlin-classes/debug"),
            File("overlay-core/build/tmp/kotlin-classes/debug"),
        ).filter { it.isDirectory }
        assertTrue("compiled classes not found", roots.isNotEmpty())
        val offenders = mutableListOf<String>()
        var scanned = 0
        roots.forEach { root ->
            root.walkTopDown().filter { it.extension == "class" }.forEach { file ->
                scanned++
                methodSlots(file).forEach { (name, slots) ->
                    if (slots > 200) offenders += "${file.relativeTo(root)}#$name slots=$slots"
                }
            }
        }
        assertTrue("scanned $scanned class files", scanned > 0)
        assertTrue(offenders.joinToString("\n"), offenders.isEmpty())
    }

    private fun methodSlots(file: File): List<Pair<String, Int>> {
        val data = file.readBytes()
        var i = 8
        fun u1(): Int = data[i++].toInt() and 0xff
        fun u2(): Int {
            val v = ((data[i].toInt() and 0xff) shl 8) or (data[i + 1].toInt() and 0xff)
            i += 2
            return v
        }
        fun u4(): Int {
            val v = (u2() shl 16) or u2()
            return v
        }
        val cpCount = u2()
        val utf8 = arrayOfNulls<String>(cpCount)
        var idx = 1
        while (idx < cpCount) {
            when (val tag = u1()) {
                1 -> {
                    val len = u2()
                    utf8[idx] = String(data, i, len, Charsets.UTF_8)
                    i += len
                }
                7, 8, 16, 19, 20 -> i += 2
                15 -> i += 3
                3, 4, 9, 10, 11, 12, 17, 18 -> i += 4
                // InvokeDynamic is tag 18 and is already covered above.
                5, 6 -> {
                    i += 8
                    idx++
                }
                else -> error("bad constant pool tag $tag in ${file.name}")
            }
            idx++
        }
        u2(); u2(); u2()
        repeat(u2()) { u2() }
        repeat(u2()) {
            u2(); u2(); u2()
            repeat(u2()) {
                u2()
                val fieldAttrLen = u4()
                i += fieldAttrLen
            }
        }
        val out = mutableListOf<Pair<String, Int>>()
        repeat(u2()) {
            u2()
            val name = utf8[u2()] ?: "?"
            val desc = utf8[u2()] ?: ""
            repeat(u2()) {
                u2()
                val methodAttrLen = u4()
                i += methodAttrLen
            }
            if (desc.startsWith("(")) out += name to slotCount(desc)
        }
        return out
    }

    private fun slotCount(desc: String): Int {
        val args = desc.substring(1, desc.indexOf(')'))
        var slots = 0
        var i = 0
        while (i < args.length) {
            when (val c = args[i]) {
                'J', 'D' -> { slots += 2; i++ }
                'B', 'C', 'F', 'I', 'S', 'Z' -> { slots += 1; i++ }
                'L' -> { slots += 1; i = args.indexOf(';', i) + 1 }
                '[' -> {
                    i++
                    while (i < args.length && args[i] == '[') i++
                    if (args[i] == 'L') i = args.indexOf(';', i) + 1 else i++
                    slots += 1
                }
                else -> error("bad descriptor $desc at $c")
            }
        }
        return slots
    }
}
