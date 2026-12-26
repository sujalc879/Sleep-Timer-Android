package com.sujal.sleeptimer

import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Test
import org.w3c.dom.Element

/**
 * Resources from every module share one namespace in the finished app. When two modules use the same name, one text or
 * icon silently replaces the other, and no module's own tests can notice it.
 */
class UniqueResourceNamesTest {
    @Test fun noTwoModulesDefineTheSameResource() {
        val root = File("..").canonicalFile
        val folders = root.walkTopDown()
            .onEnter { it.name !in IGNORED }
            .filter { it.isDirectory && it.path.endsWith("src/main/res") }
            .toList()
        val owners = sortedMapOf<String, MutableSet<String>>()
        for (folder in folders) {
            val module = folder.relativeTo(root).path.substringBefore("/src/")
            for (name in resourceNames(folder)) owners.getOrPut(name) { sortedSetOf() } += module
        }

        assertWithMessage("Modules with resources").that(folders.size).isAtLeast(MODULES_WITH_RESOURCES)
        assertWithMessage("Rename these in all but one module").that(owners.filterValues { it.size > 1 }).isEmpty()
    }

    private fun resourceNames(folder: File): Set<String> = folder.listFiles().orEmpty().flatMap { type ->
        val kind = type.name.substringBefore('-')
        type.listFiles().orEmpty().flatMap { file ->
            if (kind == "values") definedValues(file) else listOf("$kind/${file.name.substringBefore('.')}")
        }
    }.toSet()

    private fun definedValues(file: File): List<String> {
        val items = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement.childNodes
        return (0 until items.length).mapNotNull { items.item(it) as? Element }.map {
            "${it.getAttribute("type").ifEmpty { it.tagName }}/${it.getAttribute("name")}"
        }
    }

    private companion object {
        /** Build output, and applications that never ship inside this one. */
        val IGNORED = setOf("build", ".git", ".gradle", "tools", "benchmark", "baselineprofile")
        const val MODULES_WITH_RESOURCES = 9
    }
}
