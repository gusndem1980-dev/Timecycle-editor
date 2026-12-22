package com.gtavtools.timecycle

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

class XmlEditor(val original: ByteArray) {
    val document = DocumentBuilderFactory.newInstance().apply {
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        isExpandEntityReferences = false
    }.newDocumentBuilder().parse(ByteArrayInputStream(original))
    data class Parameter(val group: String, val element: Element, val initial: String) {
        val name get() = element.tagName
        val value get() = element.textContent.trim()
    }
    val parameters = mutableListOf<Parameter>()
    private data class Change(val p: Parameter, val before: String, val after: String)
    private val undo = java.util.ArrayDeque<Change>()
    private val redo = java.util.ArrayDeque<Change>()
    init {
        require(document.documentElement.tagName in listOf("timecycle_keyframe_data", "timecycle_modifier_data", "root")) { "Unsupported XML root" }
        fun visit(e: Element, path: String) {
            val children = (0 until e.childNodes.length).mapNotNull { e.childNodes.item(it) as? Element }
            if (children.isEmpty()) {
                val v = e.textContent.trim()
                if (v.isNotEmpty() && tokens(v).all { valid(it) }) parameters.add(Parameter(path,e,v))
            } else {
                val label = e.tagName + if (e.hasAttribute("name")) ": ${e.getAttribute("name")}" else ""
                children.forEach { visit(it, if(path.isEmpty()) label else "$path / $label") }
            }
        }
        visit(document.documentElement, "")
        require(parameters.isNotEmpty()) { "No editable parameters" }
    }
    private fun tokens(s: String) = s.trim().split(Regex("\\s+"))
    private fun valid(s: String) = s == "P.PPPP" || s.toDoubleOrNull()?.isFinite() == true
    fun edit(p: Parameter, value: String) {
        val v = tokens(value)
        require(v.size == tokens(p.initial).size && v.all { valid(it) }) { "Keep original value count; use finite numbers or existing template placeholders" }
        require(v.zip(tokens(p.initial)).all { (a,b) -> a != "P.PPPP" || b == "P.PPPP" }) { "Cannot introduce placeholders" }
        val after = v.joinToString(" ")
        if (after == p.value) return
        undo.push(Change(p,p.element.textContent,after)); redo.clear(); p.element.textContent = after
    }
    fun undo() { if (!undo.isEmpty()) { val c = undo.pop(); c.p.element.textContent=c.before; redo.push(c) } }
    fun redo() { if (!redo.isEmpty()) { val c = redo.pop(); c.p.element.textContent=c.after; undo.push(c) } }
    fun export(): ByteArray {
        val out = ByteArrayOutputStream()
        TransformerFactory.newInstance().newTransformer().transform(DOMSource(document),StreamResult(out))
        return out.toByteArray()
    }
}
