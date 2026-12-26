package com.addyassist.app.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import kotlin.math.max

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data class Numbered(val number: String, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data class Chart(val title: String, val unit: String, val items: List<Pair<String, Double>>) : MdBlock
    data object Divider : MdBlock
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val blocks = mutableListOf<MdBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // Fenced code or ```chart JSON visualization
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim().lowercase()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size) i++
            val body = codeLines.joinToString("\n")
            if (lang == "chart") {
                val parsedChart = parseChartJson(body)
                if (parsedChart != null) blocks.add(parsedChart)
                else blocks.add(MdBlock.Code("json", body))
            } else {
                blocks.add(MdBlock.Code(lang, body))
            }
            continue
        }

        // GFM Table
        if (trimmed.contains("|") && i + 1 < lines.size &&
            lines[i + 1].trim().matches(Regex("^\\|?[\\s:-]+\\|[\\s|:-]+$"))
        ) {
            val headers = splitTableRow(trimmed)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().contains("|") && lines[i].trim().isNotEmpty()) {
                rows.add(splitTableRow(lines[i].trim()))
                i++
            }
            blocks.add(MdBlock.Table(headers, rows))
            continue
        }

        if (trimmed == "---" || trimmed == "***") {
            blocks.add(MdBlock.Divider)
            i++
            continue
        }

        if (trimmed.startsWith("### ")) {
            blocks.add(MdBlock.Heading(3, trimmed.removePrefix("### ").trim()))
            i++
            continue
        }
        if (trimmed.startsWith("## ")) {
            blocks.add(MdBlock.Heading(2, trimmed.removePrefix("## ").trim()))
            i++
            continue
        }
        if (trimmed.startsWith("# ")) {
            blocks.add(MdBlock.Heading(1, trimmed.removePrefix("# ").trim()))
            i++
            continue
        }

        if (trimmed.startsWith(">")) {
            val qLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                qLines.add(lines[i].trim().removePrefix(">").trim())
                i++
            }
            blocks.add(MdBlock.Quote(qLines.joinToString(" ")))
            continue
        }

        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            blocks.add(MdBlock.Bullet(trimmed.drop(2).trim()))
            i++
            continue
        }

        val numMatch = Regex("^(\\d+\\.)\\s+(.*)$").find(trimmed)
        if (numMatch != null) {
            blocks.add(MdBlock.Numbered(numMatch.groupValues[1], numMatch.groupValues[2]))
            i++
            continue
        }

        blocks.add(MdBlock.Paragraph(trimmed))
        i++
    }
    return blocks
}

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

private fun parseChartJson(raw: String): MdBlock.Chart? = runCatching {
    val obj = JSONObject(raw)
    val title = obj.optString("title", "Data Summary")
    val unit = obj.optString("unit", "")
    val arr = obj.getJSONArray("items")
    val items = buildList {
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            add(item.optString("label", "#${i + 1}") to item.optDouble("value", 0.0))
        }
    }
    if (items.isEmpty()) null else MdBlock.Chart(title, unit, items)
}.getOrNull()

@Composable
private fun buildInlineAnnotated(text: String, codeBg: Color, codeColor: Color): AnnotatedString {
    val regex = Regex("(`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*]+\\*)")
    return buildAnnotatedString {
        var idx = 0
        for (match in regex.findAll(text)) {
            if (match.range.first > idx) append(text.substring(idx, match.range.first))
            val tok = match.value
            when {
                tok.startsWith("`") -> withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        background = codeBg,
                        color = codeColor,
                        fontWeight = FontWeight.Medium
                    )
                ) { append(" ${tok.drop(1).dropLast(1)} ") }
                tok.startsWith("**") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(tok.drop(2).dropLast(2))
                }
                else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(tok.drop(1).dropLast(1))
                }
            }
            idx = match.range.last + 1
        }
        if (idx < text.length) append(text.substring(idx))
    }
}

private fun highlightCode(code: String): AnnotatedString {
    val keywords = setOf(
        "fun", "val", "var", "class", "object", "return", "if", "else", "when", "for", "while",
        "const", "let", "function", "async", "await", "export", "import", "from", "def", "try",
        "catch", "finally", "true", "false", "null", "interface", "type", "suspend", "private",
        "public", "override", "package", "data"
    )
    val tokenRegex = Regex("(//.*|#.*|\"[^\"]*\"|'[^']*'|\\b\\d+(?:\\.\\d+)?\\b|\\b[A-Za-z_][A-Za-z0-9_]*\\b)")
    return buildAnnotatedString {
        var idx = 0
        for (m in tokenRegex.findAll(code)) {
            if (m.range.first > idx) append(code.substring(idx, m.range.first))
            val t = m.value
            val color = when {
                t.startsWith("//") || t.startsWith("#") -> AddyColors.CodeComment
                t.startsWith("\"") || t.startsWith("'") -> AddyColors.CodeString
                t.first().isDigit() -> AddyColors.CodeNumber
                t in keywords -> AddyColors.CodeKeyword
                else -> AddyColors.CodeText
            }
            withStyle(SpanStyle(color = color)) { append(t) }
            idx = m.range.last + 1
        }
        if (idx < code.length) append(code.substring(idx))
    }
}

/**
 * Rich ChatGPT-Pro level native Compose renderer: tables, callout cards,
 * syntax-highlighted copyable code editors, and animated bar chart cards.
 */
@Composable
fun RichMarkdownView(
    content: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val blocks = remember(content) { parseMarkdownBlocks(content) }
    val codeBg = if (isDark) Color(0x3360A5FA) else Color(0x162563EB)
    val codeColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = buildInlineAnnotated(block.text, codeBg, codeColor),
                        style = style.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                is MdBlock.Paragraph -> Text(
                    text = buildInlineAnnotated(block.text, codeBg, codeColor),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )

                is MdBlock.Bullet -> Row(modifier = Modifier.padding(start = 2.dp)) {
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Text(
                        text = buildInlineAnnotated(block.text, codeBg, codeColor),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                is MdBlock.Numbered -> Row(modifier = Modifier.padding(start = 2.dp)) {
                    Text(
                        text = block.number,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.widthIn(min = 22.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = buildInlineAnnotated(block.text, codeBg, codeColor),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                is MdBlock.Quote -> CalloutCard(
                    text = buildInlineAnnotated(block.text, codeBg, codeColor)
                )

                is MdBlock.Code -> CodeEditorCard(lang = block.lang, code = block.code)

                is MdBlock.Table -> DataTableCard(headers = block.headers, rows = block.rows)

                is MdBlock.Chart -> AnimatedBarChartCard(chart = block)

                MdBlock.Divider -> HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CalloutCard(text: AnnotatedString) {
    val isDark = LocalIsDarkTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDark) Color(0x2860A5FA) else Color(0x142563EB))
            .border(
                1.dp,
                if (isDark) Color(0x3360A5FA) else Color(0x282563EB),
                RoundedCornerShape(14.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                    )
                )
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun CodeEditorCard(lang: String, code: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AddyColors.CodeBg)
            .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AddyColors.CodeHeader)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF5F56)))
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFFBD2E)))
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF27C93F)))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = lang.ifBlank { "code" }.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8)
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy code",
                    tint = if (copied) Color(0xFF86EFAC) else Color(0xFFCBD5E1),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (copied) "Copied" else "Copy",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (copied) Color(0xFF86EFAC) else Color(0xFFCBD5E1)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                text = remember(code) { highlightCode(code) },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp
                )
            )
        }
    }
}

@Composable
private fun DataTableCard(headers: List<String>, rows: List<List<String>>) {
    val isDark = LocalIsDarkTheme.current
    val headerBg = if (isDark) Color(0x3660A5FA) else Color(0x1A2563EB)
    val altBg = if (isDark) Color(0x14FFFFFF) else Color(0x0A0F172A)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        Column {
            Row(modifier = Modifier.background(headerBg)) {
                headers.forEach { h ->
                    Text(
                        text = h.replace("**", ""),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .widthIn(min = 104.dp, max = 180.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
            rows.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier.background(if (idx % 2 == 1) altBg else Color.Transparent)
                ) {
                    headers.indices.forEach { c ->
                        Text(
                            text = row.getOrNull(c).orEmpty().replace("**", ""),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .widthIn(min = 104.dp, max = 180.dp)
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun AnimatedBarChartCard(chart: MdBlock.Chart) {
    val isDark = LocalIsDarkTheme.current
    val maxVal = remember(chart) { max(chart.items.maxOfOrNull { it.second } ?: 1.0, 1.0) }
    var animate by remember { mutableStateOf(false) }
    LaunchedEffect(chart) { animate = true }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color(0x80151F35) else Color(0xE8FFFFFF))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                imageVector = Icons.Rounded.BarChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = chart.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        chart.items.forEach { (label, value) ->
            val ratio by animateFloatAsState(
                targetValue = if (animate) (value / maxVal).toFloat().coerceIn(0.04f, 1f) else 0.04f,
                animationSpec = tween(durationMillis = 650),
                label = "chart_bar"
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = "${if (value % 1.0 == 0.0) value.toInt() else value}${chart.unit}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color(0x22FFFFFF) else Color(0x140F172A))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            )
                    )
                }
            }
        }
    }
}
