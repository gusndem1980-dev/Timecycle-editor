package com.example.core

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult


/**
 * Create an XML parser that fails closed if the platform cannot enforce the required
 * protections. All XML entry points in the editor must use this factory.
 */
internal fun secureTimecycleDocumentBuilderFactory(): DocumentBuilderFactory =
    DocumentBuilderFactory.newInstance().apply {
        setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true)
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setFeature("http://xml.org/sax/features/external-general-entities", false)
        setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        isXIncludeAware = false
        isExpandEntityReferences = false
        setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD, "")
        setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
    }

class XmlTimecycleEngine(val originalBytes: ByteArray) {

    private data class MutableParam(
        val id: String,
        val group: String,
        val tagName: String,
        val element: Element,
        val initialRaw: String,
        val initialTokens: List<String>,
        var currentRaw: String,
        var currentTokens: List<String>,
        val category: ParameterCategory,
        val hasPlaceholder: Boolean,
    )

    private val document: Document = secureTimecycleDocumentBuilderFactory()
        .newDocumentBuilder().parse(ByteArrayInputStream(checkedXmlBytes(originalBytes)))

    private val paramList = mutableListOf<MutableParam>()
    private val paramById = LinkedHashMap<String, MutableParam>()
    private val paramsByGroup = LinkedHashMap<String, MutableList<MutableParam>>()
    private val undoStack = java.util.ArrayDeque<UndoCommand>()
    private val redoStack = java.util.ArrayDeque<UndoCommand>()

    private data class ColorLink(
        val id: String,
        val baseName: String,
        val displayLabel: String,
        val group: String,
        val category: ParameterCategory,
        val rId: String,
        val gId: String,
        val bId: String,
        val isInlineVector: Boolean,
    )

    private val colorLinks = mutableListOf<ColorLink>()

    val rootTagName: String = document.documentElement.tagName
    val groupNames: List<String>

    init {
        require(rootTagName in SUPPORTED_ROOTS) {
            "Root XML tidak didukung: <$rootTagName>. Gunakan timecycle_keyframe_data, timecycle_modifier_data, atau root."
        }

        val usedIds = HashSet<String>()
        fun visit(e: Element, path: String) {
            val childElements = mutableListOf<Element>()
            val nodes = e.childNodes
            for (i in 0 until nodes.length) {
                val n = nodes.item(i)
                if (n is Element) childElements.add(n)
            }
            if (childElements.isEmpty()) {
                val raw = e.textContent?.trim().orEmpty()
                if (raw.isNotEmpty()) {
                    val toks = tokenize(raw)
                    if (toks.all { isValidToken(it) }) {
                        val normalized = toks.joinToString(" ")
                        val baseId = if (path.isEmpty()) e.tagName else "$path::${e.tagName}"
                        var uniqueId = baseId
                        var counter = 2
                        while (!usedIds.add(uniqueId)) {
                            uniqueId = "$baseId#$counter"
                            counter++
                        }
                        val mp = MutableParam(
                            id = uniqueId,
                            group = path.ifEmpty { rootTagName },
                            tagName = e.tagName,
                            element = e,
                            initialRaw = normalized,
                            initialTokens = toks,
                            currentRaw = normalized,
                            currentTokens = toks,
                            category = ParameterCategory.classify(e.tagName),
                            hasPlaceholder = toks.any { it == ParameterItem.PLACEHOLDER },
                        )
                        paramList.add(mp)
                        paramById[uniqueId] = mp
                        paramsByGroup.getOrPut(mp.group) { mutableListOf() }.add(mp)
                    }
                }
            } else {
                val attrName = if (e.hasAttribute("name")) ": ${e.getAttribute("name")}" else ""
                val label = e.tagName + attrName
                val nextPath = if (path.isEmpty()) label else "$path / $label"
                for (child in childElements) {
                    visit(child, nextPath)
                }
            }
        }

        visit(document.documentElement, "")
        require(paramList.isNotEmpty()) {
            "Tidak ditemukan parameter numerik yang dapat diedit di dalam file XML ini."
        }
        groupNames = paramsByGroup.keys.toList()
        buildColorLinks()
    }

    private fun buildColorLinks() {
        val claimedIds = HashSet<String>()
        for ((group, items) in paramsByGroup) {
            val byTag = items.associateBy { it.tagName.lowercase() }
            for (item in items) {
                if (item.id in claimedIds) continue
                val low = item.tagName.lowercase()
                val suffixMatch = when {
                    low.endsWith("_r") -> low.removeSuffix("_r") to Triple("_r", "_g", "_b")
                    low.endsWith("_red") -> low.removeSuffix("_red") to Triple("_red", "_green", "_blue")
                    else -> null
                }
                if (suffixMatch != null) {
                    val (baseLow, suffixes) = suffixMatch
                    val gItem = byTag[baseLow + suffixes.second]
                    val bItem = byTag[baseLow + suffixes.third]
                    if (gItem != null && bItem != null &&
                        gItem.currentTokens.size == item.currentTokens.size &&
                        bItem.currentTokens.size == item.currentTokens.size
                    ) {
                        val baseOriginal = item.tagName.substring(0, item.tagName.length - suffixes.first.length)
                        claimedIds.add(item.id)
                        claimedIds.add(gItem.id)
                        claimedIds.add(bItem.id)
                        colorLinks.add(
                            ColorLink(
                                id = "rgb:$group::$baseOriginal",
                                baseName = baseOriginal,
                                displayLabel = prettifyTag(baseOriginal),
                                group = group,
                                category = ParameterCategory.classify(baseOriginal),
                                rId = item.id,
                                gId = gItem.id,
                                bId = bItem.id,
                                isInlineVector = false,
                            ),
                        )
                    }
                }
            }

            for (item in items) {
                if (item.id in claimedIds) continue
                val low = item.tagName.lowercase()
                val looksLikeColor = "col" in low || "color" in low || "tint" in low || "rgb" in low
                if (looksLikeColor && (item.currentTokens.size == 3 || item.currentTokens.size == 4)) {
                    claimedIds.add(item.id)
                    colorLinks.add(
                        ColorLink(
                            id = "vec:${item.id}",
                            baseName = item.tagName,
                            displayLabel = prettifyTag(item.tagName),
                            group = group,
                            category = item.category,
                            rId = item.id,
                            gId = item.id,
                            bId = item.id,
                            isInlineVector = true,
                        ),
                    )
                }
            }
        }
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()
    fun undoLabel(): String? = undoStack.peekFirst()?.label
    fun redoLabel(): String? = redoStack.peekFirst()?.label
    fun modifiedCount(): Int = paramList.count { it.currentRaw != it.initialRaw }
    fun totalParameterCount(): Int = paramList.size
    val isModifierFile: Boolean get() = rootTagName == "timecycle_modifier_data"

    // Modifier pairs are raw values, not weather keyframes.
    // Keep the second value intact during automatic RGB operations.
    private fun automaticEditIndices(indices: Set<Int>): Set<Int> =
        if (isModifierFile) indices.intersect(setOf(0)) else indices

    fun groupParameterCount(group: String): Int = paramsByGroup[group]?.size ?: 0

    fun snapshotParameters(group: String? = null): List<ParameterItem> =
        (if (group == null) paramList else paramsByGroup[group].orEmpty()).map { it.toImmutable() }
    fun parameterById(id: String): ParameterItem? = paramById[id]?.toImmutable()

    fun snapshotColorGroups(group: String? = null): List<RgbColorGroup> {
        return (if (group == null) colorLinks.asSequence() else colorLinks.asSequence().filter { it.group == group }).mapNotNull { link ->
            val rParam = paramById[link.rId] ?: return@mapNotNull null
            val gParam = paramById[link.gId] ?: return@mapNotNull null
            val bParam = paramById[link.bId] ?: return@mapNotNull null
            if (link.isInlineVector) {
                val r = rParam.currentTokens.getOrNull(0)?.toDoubleOrNull()?.toFloat() ?: 1f
                val g = rParam.currentTokens.getOrNull(1)?.toDoubleOrNull()?.toFloat() ?: 1f
                val b = rParam.currentTokens.getOrNull(2)?.toDoubleOrNull()?.toFloat() ?: 1f
                val ir = rParam.initialTokens.getOrNull(0)?.toDoubleOrNull()?.toFloat() ?: r
                val ig = rParam.initialTokens.getOrNull(1)?.toDoubleOrNull()?.toFloat() ?: g
                val ib = rParam.initialTokens.getOrNull(2)?.toDoubleOrNull()?.toFloat() ?: b
                RgbColorGroup(
                    id = link.id,
                    baseName = link.baseName,
                    displayLabel = link.displayLabel,
                    group = link.group,
                    category = link.category,
                    rParamId = link.rId,
                    gParamId = link.gId,
                    bParamId = link.bId,
                    isInlineVector = true,
                    slotCount = 1,
                    isModified = rParam.currentRaw != rParam.initialRaw,
                    colors = listOf(ColorMath.hdrRgbToDisplayColor(r, g, b)),
                    initialColors = listOf(ColorMath.hdrRgbToDisplayColor(ir, ig, ib)),
                    rawChannels = listOf(Triple(r, g, b)),
                    initialRawChannels = listOf(Triple(ir, ig, ib)),
                )
            } else {
                val count = rParam.currentTokens.size
                val raws = ArrayList<Triple<Float, Float, Float>>(count)
                val initRaws = ArrayList<Triple<Float, Float, Float>>(count)
                val colors = ArrayList<androidx.compose.ui.graphics.Color>(count)
                val initColors = ArrayList<androidx.compose.ui.graphics.Color>(count)
                for (i in 0 until count) {
                    val r = rParam.currentTokens.getOrNull(i)?.toDoubleOrNull()?.toFloat() ?: 0f
                    val g = gParam.currentTokens.getOrNull(i)?.toDoubleOrNull()?.toFloat() ?: 0f
                    val b = bParam.currentTokens.getOrNull(i)?.toDoubleOrNull()?.toFloat() ?: 0f
                    val ir = rParam.initialTokens.getOrNull(i)?.toDoubleOrNull()?.toFloat() ?: r
                    val ig = gParam.initialTokens.getOrNull(i)?.toDoubleOrNull()?.toFloat() ?: g
                    val ib = bParam.initialTokens.getOrNull(i)?.toDoubleOrNull()?.toFloat() ?: b
                    raws.add(Triple(r, g, b))
                    initRaws.add(Triple(ir, ig, ib))
                    colors.add(ColorMath.hdrRgbToDisplayColor(r, g, b))
                    initColors.add(ColorMath.hdrRgbToDisplayColor(ir, ig, ib))
                }
                RgbColorGroup(
                    id = link.id,
                    baseName = link.baseName,
                    displayLabel = link.displayLabel,
                    group = link.group,
                    category = link.category,
                    rParamId = link.rId,
                    gParamId = link.gId,
                    bParamId = link.bId,
                    isInlineVector = false,
                    slotCount = count,
                    isModified = (rParam.currentRaw != rParam.initialRaw) ||
                        (gParam.currentRaw != gParam.initialRaw) ||
                        (bParam.currentRaw != bParam.initialRaw),
                    colors = colors,
                    initialColors = initColors,
                    rawChannels = raws,
                    initialRawChannels = initRaws,
                )
            }
        }.toList()
    }

    fun editModifierScalar(paramId: String, value: Float, rangeMode: String): Boolean {
        require(isModifierFile) { "Modifier file required." }
        require(rangeMode in setOf("Safe", "Advanced", "Expert"))
        require(value.isFinite())
        val mp = paramById[paramId] ?: error("Parameter not found.")
        val originalToken = mp.initialTokens.first()
        val original = originalToken.toFloatOrNull() ?: error("Invalid original scalar.")
        val current = mp.currentTokens.first().toFloatOrNull() ?: error("Invalid current scalar.")
        val bounds = ModifierRangeRegistry.bounds(mp.tagName, original, current, rangeMode)
        val tokens = mp.currentTokens.toMutableList()
        tokens[0] = ModifierRangeRegistry.quantizedToken(mp.tagName, value, original, originalToken, bounds, rangeMode)
        return editParameterRaw(paramId, tokens.joinToString(" "), "Modifier ${mp.tagName}")
    }

    fun editParameterRaw(paramId: String, newRawValue: String, label: String = "Edit Parameter"): Boolean {
        val mp = paramById[paramId] ?: error("Parameter tidak ditemukan")
        val validated = validateValue(mp, newRawValue)
        if (validated == mp.currentRaw) return false
        return applyEditsAtomic(label, listOf(ParamEdit(mp.id, mp.currentRaw, validated)))
    }

    fun editColorGroup(
        colorGroup: RgbColorGroup,
        r: Float,
        g: Float,
        b: Float,
        slotIndices: Set<Int>,
        label: String = "Ubah Warna ${colorGroup.displayLabel}",
    ): Boolean {
        val edits = mutableListOf<ParamEdit>()
        if (colorGroup.isInlineVector) {
            val mp = paramById[colorGroup.rParamId] ?: return false
            val next = mp.currentTokens.toMutableList()
            if (next.size >= 3) {
                if (next[0] != ParameterItem.PLACEHOLDER) next[0] = ColorMath.formatLikeToken(r.toDouble(), mp.initialTokens[0])
                if (next[1] != ParameterItem.PLACEHOLDER) next[1] = ColorMath.formatLikeToken(g.toDouble(), mp.initialTokens[1])
                if (next[2] != ParameterItem.PLACEHOLDER) next[2] = ColorMath.formatLikeToken(b.toDouble(), mp.initialTokens[2])
                val afterRaw = next.joinToString(" ")
                if (afterRaw != mp.currentRaw) {
                    edits.add(ParamEdit(mp.id, mp.currentRaw, afterRaw))
                }
            }
        } else {
            val targets = listOf(
                colorGroup.rParamId to r.toDouble(),
                colorGroup.gParamId to g.toDouble(),
                colorGroup.bParamId to b.toDouble(),
            )
            for ((pid, value) in targets) {
                val mp = paramById[pid] ?: continue
                val next = mp.currentTokens.toMutableList()
                var changed = false
                for (slot in automaticEditIndices(slotIndices)) {
                    if (slot in next.indices && next[slot] != ParameterItem.PLACEHOLDER) {
                        val formatted = ColorMath.formatLikeToken(value.coerceAtLeast(0.0), mp.initialTokens[slot])
                        if (formatted != next[slot]) {
                            next[slot] = formatted
                            changed = true
                        }
                    }
                }
                if (changed) {
                    edits.add(ParamEdit(mp.id, mp.currentRaw, next.joinToString(" ")))
                }
            }
        }
        return applyEditsAtomic(label, edits)
    }

    fun applyBatchOperation(
        targetIds: Collection<String>,
        slotIndices: Set<Int>,
        opType: BatchOpType,
        numericArg: Double = 1.0,
        activeSlotIndex: Int = 0,
        tintRgb: Triple<Float, Float, Float> = Triple(1f, 1f, 1f),
    ): Int {
        if (isModifierFile && opType == BatchOpType.COPY_ACTIVE_SLOT) return 0
        val edits = mutableListOf<ParamEdit>()
        for (id in targetIds) {
            val mp = paramById[id] ?: continue
            val next = mp.currentTokens.toMutableList()
            val lowTag = mp.tagName.lowercase()
            var changed = false
            for (slot in automaticEditIndices(slotIndices)) {
                if (slot !in next.indices) continue
                val currentTok = next[slot]
                if (currentTok == ParameterItem.PLACEHOLDER) continue
                val currentVal = currentTok.toDoubleOrNull() ?: continue
                val newVal: Double = when (opType) {
                    BatchOpType.MULTIPLY -> currentVal * numericArg
                    BatchOpType.OFFSET -> currentVal + numericArg
                    BatchOpType.SET -> numericArg
                    BatchOpType.COPY_ACTIVE_SLOT -> {
                        val srcTok = mp.currentTokens.getOrNull(activeSlotIndex.coerceIn(0, mp.currentTokens.lastIndex))
                        if (srcTok == null || srcTok == ParameterItem.PLACEHOLDER) currentVal
                        else srcTok.toDoubleOrNull() ?: currentVal
                    }
                    BatchOpType.RGB_TINT -> {
                        when {
                            lowTag.endsWith("_r") || lowTag.endsWith("_red") -> currentVal * tintRgb.first
                            lowTag.endsWith("_g") || lowTag.endsWith("_green") -> currentVal * tintRgb.second
                            lowTag.endsWith("_b") || lowTag.endsWith("_blue") -> currentVal * tintRgb.third
                            else -> currentVal
                        }
                    }
                    BatchOpType.RESET -> {
                        val initTok = mp.initialTokens.getOrNull(slot) ?: currentTok
                        if (initTok != currentTok) {
                            next[slot] = initTok
                            changed = true
                        }
                        continue
                    }
                }
                if (newVal.isFinite()) {
                    val formatted = ColorMath.formatLikeToken(newVal, mp.initialTokens[slot])
                    if (formatted != next[slot]) {
                        next[slot] = formatted
                        changed = true
                    }
                }
            }
            if (changed) {
                edits.add(ParamEdit(mp.id, mp.currentRaw, next.joinToString(" ")))
            }
        }
        val applied = applyEditsAtomic("Batch: ${opType.label}", edits)
        return if (applied) edits.size else 0
    }

    @Synchronized
    fun applyEditsAtomic(label: String, edits: List<ParamEdit>): Boolean {
        val effective = edits.filter { it.beforeRaw != it.afterRaw }
        if (effective.isEmpty()) return false
        require(effective.map { it.paramId }.distinct().size == effective.size) { "Parameter duplikat dalam satu operasi." }
        for (edit in effective) {
            val mp = paramById[edit.paramId] ?: error("Parameter tidak ditemukan: ${edit.paramId}")
            require(mp.currentRaw == edit.beforeRaw) { "Nilai parameter telah berubah: ${edit.paramId}" }
            validateValue(mp, edit.afterRaw)
        }
        cachedExport = null
        for (edit in effective) {
            val mp = paramById.getValue(edit.paramId)
            val toks = tokenize(edit.afterRaw)
            mp.currentRaw = edit.afterRaw
            mp.currentTokens = toks
            mp.element.textContent = edit.afterRaw
        }
        undoStack.push(UndoCommand(label, effective))
        redoStack.clear()
        trimUndoHistory()
        return true
    }

    private fun trimUndoHistory() {
        var retainedEdits = undoStack.sumOf { it.edits.size.toLong() }
        while (undoStack.size > 1 &&
            (undoStack.size > MAX_HISTORY || retainedEdits > MAX_HISTORY_EDITS)) {
            retainedEdits -= undoStack.removeLast().edits.size.toLong()
        }
    }

    @Synchronized
    fun undo(): UndoCommand? {
        val cmd = undoStack.pollFirst() ?: return null
        cachedExport = null
        for (edit in cmd.edits.asReversed()) {
            val mp = paramById[edit.paramId] ?: continue
            mp.currentRaw = edit.beforeRaw
            mp.currentTokens = tokenize(edit.beforeRaw)
            mp.element.textContent = edit.beforeRaw
        }
        redoStack.push(cmd)
        return cmd
    }

    @Synchronized
    fun redo(): UndoCommand? {
        val cmd = redoStack.pollFirst() ?: return null
        cachedExport = null
        for (edit in cmd.edits) {
            val mp = paramById[edit.paramId] ?: continue
            mp.currentRaw = edit.afterRaw
            mp.currentTokens = tokenize(edit.afterRaw)
            mp.element.textContent = edit.afterRaw
        }
        undoStack.push(cmd)
        return cmd
    }

    fun diffEntries(): List<DiffEntry> {
        return paramList
            .filter { it.currentRaw != it.initialRaw }
            .map { DiffEntry(it.id, it.tagName, it.group, it.initialRaw, it.currentRaw) }
    }

    fun samplePreviewScene(hour: Float, useOriginal: Boolean = false, group: String? = null): PreviewSceneState {
        val previewParams = if (group == null) paramList else paramList.filter { it.group == group }
        val previewColors = if (group == null) colorLinks else colorLinks.filter { it.group == group }
        fun sampleFloat(keywords: List<String>, default: Float): Float {
            val match = previewParams.firstOrNull { mp ->
                val low = mp.tagName.lowercase()
                keywords.any { it == low }
            } ?: previewParams.firstOrNull { mp ->
                val low = mp.tagName.lowercase()
                keywords.any { it in low }
            } ?: return default
            val src = if (useOriginal) match.initialTokens else match.currentTokens
            val floats = src.mapNotNull { if (it == ParameterItem.PLACEHOLDER) null else it.toDoubleOrNull()?.toFloat() }
            return ColorMath.sampleSlotsAtHour(floats, hour, default)
        }

        fun sampleColor(baseNames: List<String>, default: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color {
            val link = previewColors.firstOrNull { l ->
                val low = l.baseName.lowercase()
                baseNames.any { it == low }
            } ?: previewColors.firstOrNull { l ->
                val low = l.baseName.lowercase()
                baseNames.any { it in low }
            }
            if (link == null) return default
            val rParam = paramById[link.rId] ?: return default
            val gParam = paramById[link.gId] ?: return default
            val bParam = paramById[link.bId] ?: return default
            if (link.isInlineVector) {
                val toks = if (useOriginal) rParam.initialTokens else rParam.currentTokens
                val r = toks.getOrNull(0)?.toDoubleOrNull()?.toFloat() ?: default.red
                val g = toks.getOrNull(1)?.toDoubleOrNull()?.toFloat() ?: default.green
                val b = toks.getOrNull(2)?.toDoubleOrNull()?.toFloat() ?: default.blue
                return ColorMath.hdrRgbToDisplayColor(r, g, b)
            }
            val rs = (if (useOriginal) rParam.initialTokens else rParam.currentTokens).mapNotNull { it.toDoubleOrNull()?.toFloat() }
            val gs = (if (useOriginal) gParam.initialTokens else gParam.currentTokens).mapNotNull { it.toDoubleOrNull()?.toFloat() }
            val bs = (if (useOriginal) bParam.initialTokens else bParam.currentTokens).mapNotNull { it.toDoubleOrNull()?.toFloat() }
            val r = ColorMath.sampleSlotsAtHour(rs, hour, default.red)
            val g = ColorMath.sampleSlotsAtHour(gs, hour, default.green)
            val b = ColorMath.sampleSlotsAtHour(bs, hour, default.blue)
            return ColorMath.hdrRgbToDisplayColor(r, g, b)
        }

        val h = ((hour % 24f) + 24f) % 24f
        val isNightFactor = when {
            h < 5f -> 1f
            h < 6.8f -> 1f - ColorMath.smoothstep((h - 5f) / 1.8f)
            h < 18.5f -> 0f
            h < 20.5f -> ColorMath.smoothstep((h - 18.5f) / 2.0f)
            else -> 1f
        }

        val zenith = sampleColor(
            listOf("sky_zenith_col", "sky_zenith_transition_col", "zenith_col"),
            androidx.compose.ui.graphics.Color(0xFF1E4D8C),
        )
        val azimuth = sampleColor(
            listOf("sky_azimuth_east_col", "sky_azimuth_west_col", "sky_azimuth_transition_col", "azimuth_col"),
            androidx.compose.ui.graphics.Color(0xFF4D88B8),
        )
        val horizon = sampleColor(
            listOf("sky_horizon_col", "sky_azimuth_transition_col", "sky_azimuth_east_col", "fog_east_col", "horizon_col"),
            androidx.compose.ui.graphics.Color(0xFFE3A972),
        )
        val sunColor = sampleColor(
            listOf("sky_sun_col", "sky_sun_disc_col", "sun_col"),
            androidx.compose.ui.graphics.Color(0xFFFFD18A),
        )
        val moonColor = sampleColor(
            listOf("sky_moon_col", "fog_moon_col", "moon_col"),
            androidx.compose.ui.graphics.Color(0xFFBBD7FF),
        )
        val cloudBase = sampleColor(
            listOf("sky_cloud_base_col", "sky_cloud_mid_col", "cloud_base_col", "cloud_mid_col"),
            androidx.compose.ui.graphics.Color(0xFFDDE6F0),
        )
        val cloudEdge = sampleColor(
            listOf("sky_small_cloud_col", "sky_cloud_mid_col", "cloud_edge_col", "sky_cloud_shadow_col", "cloud_shadow_col"),
            androidx.compose.ui.graphics.Color(0xFFFFDDB0),
        )
        val fogColor = sampleColor(
            listOf("fog_col", "fog_near_col", "fog_east_col", "fog_haze_col", "haze_col"),
            androidx.compose.ui.graphics.Color(0xFFB6C7D6),
        )
        val ambientColor = sampleColor(
            listOf("light_natural_amb_down_col", "light_amb_down_col", "light_directional_amb_col", "amb_col"),
            androidx.compose.ui.graphics.Color(0xFF3E4C5E),
        )
        val directionalColor = sampleColor(
            listOf("light_dir_col", "dir_col"),
            androidx.compose.ui.graphics.Color(0xFFFFDFB0),
        )
        val waterColor = sampleColor(
            listOf("water_col", "water_reflection_col", "postfx_correct_col"),
            androidx.compose.ui.graphics.Color(0xFF1F4B66),
        )

        val sunSize = sampleFloat(listOf("sky_sun_disc_size", "sun_disc_size"), 1.0f).coerceIn(0.4f, 2.8f)
        val rawSunHdr = sampleFloat(listOf("sky_sun_hdr", "sun_hdr"), 1.2f)
        val rawLightDirMult = sampleFloat(listOf("light_dir_mult"), 1.0f)
        // Real GTA V XML uses sky_sun_hdr 5..50+ (and light_dir_mult 0..20)
        val sunIntensity = if (rawSunHdr > 4f) {
            ((rawSunHdr / 32f) + (rawLightDirMult / 25f)).coerceIn(0.3f, 2.8f)
        } else {
            rawSunHdr.coerceIn(0.1f, 3.0f)
        }
        val cloudDensity = sampleFloat(listOf("sky_cloud_overall_strength", "cloud_density", "sky_cloud_density_mult"), 0.45f)
            .coerceIn(0f, 1f)
        val rawFogDensity = sampleFloat(listOf("fog_density", "fog_haze_density"), 0.28f)
        // Real GTA V XML uses fog_density from 0.5 up to 150+
        val fogDensity = when {
            rawFogDensity <= 1.0f -> rawFogDensity.coerceIn(0f, 1f)
            rawFogDensity <= 10f -> (0.28f + (rawFogDensity - 1f) * 0.055f).coerceIn(0f, 0.82f)
            else -> (0.72f + (kotlin.math.ln1p(rawFogDensity - 10f) / 14f)).coerceIn(0.72f, 0.96f)
        }
        val exposure = sampleFloat(listOf("postfx_exposure", "exposure"), 0.0f).coerceIn(-1.5f, 1.5f)
        val contrast = sampleFloat(listOf("postfx_correct_contrast", "contrast"), 1.0f).coerceIn(0.6f, 1.6f)
        val rawSaturation = sampleFloat(listOf("postfx_saturation", "saturation"), 1.0f)
        val rawDesaturation = sampleFloat(listOf("postfx_desaturation"), 0.0f)
        val saturation = (rawSaturation * (1f - rawDesaturation.coerceIn(0f, 1f))).coerceIn(0.2f, 2.0f)
        val bloom = sampleFloat(listOf("postfx_intensity_bloom", "bloom_intensity", "bloom"), 0.55f).coerceIn(0f, 1.8f)
        val rawStreet = sampleFloat(
            listOf("light_artificial_ext_down_intensity", "light_artificial_ext_up_intensity", "light_artificial_ext_mult", "emissive_mult"),
            isNightFactor,
        )
        val streetGlow = if (rawStreet in 0.001f..0.25f) rawStreet * 6f else rawStreet.coerceIn(0f, 2f)

        return PreviewSceneState(
            hour = h,
            zenithColor = zenith,
            azimuthColor = azimuth,
            horizonColor = horizon,
            sunColor = sunColor,
            sunSize = sunSize,
            sunIntensity = sunIntensity,
            moonColor = moonColor,
            cloudBaseColor = cloudBase,
            cloudEdgeColor = cloudEdge,
            cloudDensity = cloudDensity,
            fogColor = fogColor,
            fogDensity = fogDensity,
            ambientColor = ambientColor,
            directionalColor = directionalColor,
            waterColor = waterColor,
            exposure = exposure,
            contrast = contrast,
            saturation = saturation,
            bloomIntensity = bloom,
            streetLightGlow = (streetGlow * 0.55f + isNightFactor * 0.55f).coerceIn(0f, 1.2f),
        )
    }

    @Synchronized
    fun exportValidatedBytes(): ByteArray {
        val bytes = exportBytes()
        validateExport(originalBytes, bytes, snapshotParameters().associate { it.id to it.tokens })
        return bytes
    }

    private var cachedExport: ByteArray? = null

    @Synchronized
    fun exportBytes(): ByteArray {
        cachedExport?.let { return it.copyOf() }
        val out = ByteArrayOutputStream()
        val transformerFactory = TransformerFactory.newInstance().apply {
            setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "")
        }
        val transformer = transformerFactory.newTransformer().apply {
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
            // Preserve original file indentation/whitespace (prevents double blank lines on large GTA V XMLs)
            setOutputProperty(OutputKeys.INDENT, "no")
        }
        transformer.transform(DOMSource(document), StreamResult(out))
        val bytes = out.toByteArray()
        // Bound retained memory; large exports are returned without an extra cached copy.
        if (bytes.size <= MAX_CACHED_EXPORT_BYTES) {
            cachedExport = bytes
            return bytes.copyOf()
        }
        return bytes
    }

    private fun validateValue(mp: MutableParam, value: String): String {
        val toks = tokenize(value)
        require(toks.size == mp.initialTokens.size) {
            "Jumlah nilai harus tetap ${mp.initialTokens.size} (saat ini ${toks.size})."
        }
        require(toks.all { isValidToken(it) }) {
            "Gunakan angka valid (finite) atau placeholder template P.PPPP yang sudah ada."
        }
        require(toks.zip(mp.initialTokens).all { (a, b) -> a != ParameterItem.PLACEHOLDER || b == ParameterItem.PLACEHOLDER }) {
            "Tidak dapat menambahkan placeholder P.PPPP baru."
        }
        return toks.joinToString(" ")
    }

    private fun MutableParam.toImmutable(): ParameterItem = ParameterItem(
        id = id,
        group = group,
        tagName = tagName,
        initialRaw = initialRaw,
        currentRaw = currentRaw,
        tokens = currentTokens,
        initialTokens = initialTokens,
        category = category,
        hasPlaceholder = hasPlaceholder,
    )

    companion object {
        private const val MAX_HISTORY = 100
        private const val MAX_HISTORY_EDITS = 50_000L
        private const val MAX_CACHED_EXPORT_BYTES = 4 * 1024 * 1024
        private val SUPPORTED_ROOTS = setOf("timecycle_keyframe_data", "timecycle_modifier_data", "root")
        private val WHITESPACE = Regex("\\s+")

        fun validateExport(original: ByteArray, exported: ByteArray, expectedTokens: Map<String, List<String>>? = null) {
            val before = XmlTimecycleEngine(original)
            val after = XmlTimecycleEngine(exported)
            require(before.rootTagName == after.rootTagName) { "Root XML berubah." }
            require(before.groupNames == after.groupNames) { "Struktur grup XML berubah." }
            // Preserve the complete XML node tree, not only element names and attributes.
            // Text is allowed to change only inside parameter elements that the editor owns.
            val editableElements = before.paramList.map { it.element }.toSet()
            fun verifyNode(a: org.w3c.dom.Node, b: org.w3c.dom.Node) {
                require(a.nodeType == b.nodeType && a.nodeName == b.nodeName) {
                    "Tipe atau urutan node XML berubah: ${a.nodeName}"
                }
                when (a.nodeType) {
                    org.w3c.dom.Node.ELEMENT_NODE -> {
                        val ae = a as org.w3c.dom.Element
                        val be = b as org.w3c.dom.Element
                        require(ae.attributes.length == be.attributes.length) {
                            "Jumlah atribut berubah: ${ae.tagName}"
                        }
                        for (i in 0 until ae.attributes.length) {
                            val attr = ae.attributes.item(i)
                            require(be.hasAttribute(attr.nodeName) && be.getAttribute(attr.nodeName) == attr.nodeValue) {
                                "Atribut XML berubah: ${attr.nodeName}"
                            }
                        }
                    }
                    org.w3c.dom.Node.TEXT_NODE,
                    org.w3c.dom.Node.CDATA_SECTION_NODE -> {
                        val parent = a.parentNode as? org.w3c.dom.Element
                        if (parent == null || parent !in editableElements) {
                            require(a.nodeValue == b.nodeValue) {
                                "Konten XML non-parameter berubah pada ${parent?.tagName ?: a.nodeName}."
                            }
                        }
                    }
                    org.w3c.dom.Node.COMMENT_NODE -> require(a.nodeValue == b.nodeValue) {
                        "Komentar XML berubah."
                    }
                    org.w3c.dom.Node.PROCESSING_INSTRUCTION_NODE -> {
                        require(a.nodeValue == b.nodeValue) { "Processing instruction XML berubah." }
                    }
                }
                require(a.childNodes.length == b.childNodes.length) {
                    "Jumlah node anak berubah: ${a.nodeName}"
                }
                for (i in 0 until a.childNodes.length) {
                    verifyNode(a.childNodes.item(i), b.childNodes.item(i))
                }
            }
            verifyNode(before.document, after.document)
            val expected = before.snapshotParameters().associateBy { it.id }
            val actual = after.snapshotParameters().associateBy { it.id }
            require(expected.keys == actual.keys) { "Identitas parameter XML berubah." }
            require(expectedTokens == null || expectedTokens.keys == actual.keys) { "Identitas parameter aktif berubah." }
            for ((id, p) in expected) {
                val q = actual.getValue(id)
                require(expectedTokens == null || expectedTokens[id] == q.tokens) {
                    "Nilai ekspor tidak sesuai editing: ${p.tagName}"
                }
                require(p.tokens.size == q.tokens.size) { "Jumlah slot berubah: ${p.tagName}" }
                require(q.tokens.all { isValidToken(it) }) { "Nilai tidak valid: ${p.tagName}" }
                require(q.tokens.zip(p.tokens).all { (a, b) -> a != ParameterItem.PLACEHOLDER || b == ParameterItem.PLACEHOLDER }) {
                    "Placeholder baru: ${p.tagName}"
                }
            }
        }

        fun tokenize(s: String): List<String> = s.trim().split(WHITESPACE).filter { it.isNotEmpty() }

        fun isValidToken(s: String): Boolean {
            return s == ParameterItem.PLACEHOLDER || s.toDoubleOrNull()?.isFinite() == true
        }

        fun checkedXmlBytes(bytes: ByteArray): ByteArray {
            val clean = stripBom(bytes)
            require(clean.none { it == 0.toByte() }) { "XML harus menggunakan encoding UTF-8 tanpa byte NUL." }
            val source = try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(clean)).toString()
            } catch (e: java.nio.charset.CharacterCodingException) {
                throw IllegalArgumentException("Encoding XML UTF-8 tidak valid.", e)
            }
            require(!source.contains("<!DOCTYPE", true) && !source.contains("<!ENTITY", true)) { "DTD dan ENTITY tidak diizinkan." }
            return clean
        }

        fun stripBom(bytes: ByteArray): ByteArray {
            return if (bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte()
            ) {
                bytes.copyOfRange(3, bytes.size)
            } else {
                bytes
            }
        }

        fun prettifyTag(raw: String): String {
            return raw.replace("_", " ")
                .split(" ")
                .filter { it.isNotEmpty() }
                .joinToString(" ") { part ->
                    part.replaceFirstChar { it.uppercase() }
                }
        }
    }
}
