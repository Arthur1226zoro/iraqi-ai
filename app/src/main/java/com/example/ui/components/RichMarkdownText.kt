package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class BulletList(val items: List<String>, val ordered: Boolean) : MdBlock
    data class BlockQuote(val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class MathBlock(val expression: String) : MdBlock
    data class TableBlock(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data object Divider : MdBlock
}

@Composable
fun RichMarkdownText(
    markdown: String,
    isArabicUi: Boolean,
    onPushCodeToGitHub: ((code: String, language: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val uriHandler = LocalUriHandler.current

    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            blocks.forEach { block ->
                when (block) {
                    is MdBlock.Heading -> {
                        val style = when (block.level) {
                            1 -> MaterialTheme.typography.titleLarge
                            2 -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = parseInlineMarkdown(block.text, MaterialTheme.colorScheme.primary, uriHandler),
                            style = style,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    is MdBlock.Paragraph -> {
                        Text(
                            text = parseInlineMarkdown(block.text, MaterialTheme.colorScheme.primary, uriHandler),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    is MdBlock.BulletList -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            block.items.forEachIndexed { idx, item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (block.ordered) "${idx + 1}." else "•",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = parseInlineMarkdown(item, MaterialTheme.colorScheme.primary, uriHandler),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    is MdBlock.BlockQuote -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(20.dp)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = parseInlineMarkdown(block.text, MaterialTheme.colorScheme.primary, uriHandler),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is MdBlock.CodeBlock -> {
                        CodeBlockCard(
                            language = block.language,
                            code = block.code,
                            isArabicUi = isArabicUi,
                            onPushToGitHub = onPushCodeToGitHub
                        )
                    }

                    is MdBlock.MathBlock -> {
                        MathFormulaCard(expression = block.expression)
                    }

                    is MdBlock.TableBlock -> {
                        MarkdownTableCard(headers = block.headers, rows = block.rows)
                    }

                    is MdBlock.Divider -> {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    isArabicUi: Boolean,
    onPushToGitHub: ((String, String) -> Unit)?
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    // Code is always LTR
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0D1117),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF263040), RoundedCornerShape(14.dp))
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF161D27))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = language.ifBlank { "code" }.uppercase(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF34D399)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onPushToGitHub != null) {
                            IconButton(
                                onClick = { onPushToGitHub(code, language.ifBlank { "txt" }) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudUpload,
                                    contentDescription = "Push to GitHub",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(code))
                                copied = true
                            }
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = "Copy code",
                                tint = if (copied) Color(0xFF34D399) else Color(0xFFCBD5E1),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (copied) (if (isArabicUi) "تم النسخ" else "Copied") else (if (isArabicUi) "نسخ" else "Copy"),
                                color = if (copied) Color(0xFF34D399) else Color(0xFFCBD5E1),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = code,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        }
    }
}

@Composable
private fun MathFormulaCard(expression: String) {
    val prettified = remember(expression) { prettifyLatex(expression) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Functions,
                    contentDescription = "Equation",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = prettified,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MarkdownTableCard(headers: List<String>, rows: List<List<String>>) {
    val scroll = rememberScrollState()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier
                .horizontalScroll(scroll)
                .width(IntrinsicSize.Max)
        ) {
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                    .padding(vertical = 8.dp, horizontal = 10.dp)
            ) {
                headers.forEach { header ->
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .width(140.dp)
                            .padding(horizontal = 6.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            rows.forEachIndexed { rIdx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (rIdx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                            else Color.Transparent
                        )
                        .padding(vertical = 7.dp, horizontal = 10.dp)
                ) {
                    headers.indices.forEach { cIdx ->
                        Text(
                            text = row.getOrElse(cIdx) { "" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .width(140.dp)
                                .padding(horizontal = 6.dp)
                        )
                    }
                }
                if (rIdx < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }
            }
        }
    }
}

private fun isSafeHttpUrl(url: String): Boolean {
    return try {
        val uri = android.net.Uri.parse(url.trim())
        uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() &&
            uri.userInfo == null
    } catch (_: Exception) {
        false
    }
}

private fun AnnotatedString.Builder.appendSafeLink(
    label: String,
    url: String,
    accentColor: Color,
    uriHandler: UriHandler
) {
    if (!isSafeHttpUrl(url)) {
        append(label)
        return
    }
    withLink(
        LinkAnnotation.Url(
            url = url,
            styles = TextLinkStyles(
                style = SpanStyle(
                    color = accentColor,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.Medium
                )
            ),
            linkInteractionListener = {
                try {
                    uriHandler.openUri(url)
                } catch (_: Exception) {
                }
            }
        )
    ) {
        append(label)
    }
}

private fun parseInlineMarkdown(
    input: String,
    accentColor: Color,
    uriHandler: UriHandler
): AnnotatedString {
    val normalized = prettifyInlineMath(input)
    return buildAnnotatedString {
        var i = 0
        while (i < normalized.length) {
            when {
                // Markdown link: [label](url)
                normalized[i] == '[' -> {
                    val closeBracket = normalized.indexOf(']', i + 1)
                    if (closeBracket != -1 && closeBracket + 1 < normalized.length && normalized[closeBracket + 1] == '(') {
                        val closeParen = normalized.indexOf(')', closeBracket + 2)
                        if (closeParen != -1) {
                            val label = normalized.substring(i + 1, closeBracket)
                            val rawUrl = normalized.substring(closeBracket + 2, closeParen).trim()
                            appendSafeLink(label, rawUrl, accentColor, uriHandler)
                            i = closeParen + 1
                            continue
                        }
                    }
                    append('[')
                    i++
                }
                // Bare HTTPS URL only. Insecure HTTP and other schemes stay plain text.
                normalized.startsWith("https://", i, ignoreCase = true) -> {
                    var end = i
                    while (end < normalized.length && !normalized[end].isWhitespace() &&
                        normalized[end] !in listOf(')', ']', '>', ',', ';', '"', '\'')
                    ) {
                        end++
                    }
                    val rawUrl = normalized.substring(i, end).trimEnd('.')
                    appendSafeLink(rawUrl, rawUrl, accentColor, uriHandler)
                    i += rawUrl.length
                }
                normalized.startsWith("**", i) -> {
                    val end = normalized.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(normalized.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append("**")
                        i += 2
                    }
                }
                normalized[i] == '`' -> {
                    val end = normalized.indexOf('`', i + 1)
                    if (end != -1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                background = accentColor.copy(alpha = 0.14f),
                                color = accentColor,
                                fontSize = 13.sp
                            )
                        ) {
                            append(" ${normalized.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        append('`')
                        i++
                    }
                }
                normalized[i] == '*' && (i + 1 < normalized.length && normalized[i + 1] != ' ') -> {
                    val end = normalized.indexOf('*', i + 1)
                    if (end != -1 && end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(normalized.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append('*')
                        i++
                    }
                }
                else -> {
                    append(normalized[i])
                    i++
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.lines()
    val blocks = mutableListOf<MdBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isBlank()) {
            i++
            continue
        }

        // Fenced Code Block
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size) i++
            blocks.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            continue
        }

        // Display Math Block $$ ... $$
        if (trimmed.startsWith("$$")) {
            if (trimmed.endsWith("$$") && trimmed.length > 4) {
                blocks.add(MdBlock.MathBlock(trimmed.removePrefix("$$").removeSuffix("$$").trim()))
                i++
            } else {
                val mathLines = mutableListOf(trimmed.removePrefix("$$"))
                i++
                while (i < lines.size && !lines[i].trim().endsWith("$$")) {
                    mathLines.add(lines[i])
                    i++
                }
                if (i < lines.size) {
                    mathLines.add(lines[i].trim().removeSuffix("$$"))
                    i++
                }
                blocks.add(MdBlock.MathBlock(mathLines.joinToString(" ").trim()))
            }
            continue
        }

        // Table detection
        if (trimmed.startsWith("|") && i + 1 < lines.size && isTableSeparator(lines[i + 1])) {
            val headers = splitTableRow(trimmed)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().startsWith("|")) {
                rows.add(splitTableRow(lines[i].trim()))
                i++
            }
            blocks.add(MdBlock.TableBlock(headers, rows))
            continue
        }

        // Divider
        if (trimmed == "---" || trimmed == "***") {
            blocks.add(MdBlock.Divider)
            i++
            continue
        }

        // Headings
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

        // BlockQuote
        if (trimmed.startsWith(">")) {
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quoteLines.add(lines[i].trim().removePrefix(">").trim())
                i++
            }
            blocks.add(MdBlock.BlockQuote(quoteLines.joinToString("\n")))
            continue
        }

        // Unordered list
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            val items = mutableListOf<String>()
            while (i < lines.size) {
                val t = lines[i].trim()
                if (t.startsWith("- ") || t.startsWith("* ")) {
                    items.add(t.drop(2).trim())
                    i++
                } else break
            }
            blocks.add(MdBlock.BulletList(items, ordered = false))
            continue
        }

        // Ordered list
        if (trimmed.matches(Regex("^\\d+\\.\\s+.*"))) {
            val items = mutableListOf<String>()
            while (i < lines.size) {
                val t = lines[i].trim()
                if (t.matches(Regex("^\\d+\\.\\s+.*"))) {
                    items.add(t.replaceFirst(Regex("^\\d+\\.\\s+"), "").trim())
                    i++
                } else break
            }
            blocks.add(MdBlock.BulletList(items, ordered = true))
            continue
        }

        // Paragraph
        val paraLines = mutableListOf<String>()
        while (i < lines.size) {
            val t = lines[i].trim()
            if (t.isBlank() || t.startsWith("```") || t.startsWith("$$") || t.startsWith("#") ||
                t.startsWith(">") || t.startsWith("- ") || t.startsWith("* ") ||
                t.matches(Regex("^\\d+\\.\\s+.*")) || (t.startsWith("|") && i + 1 < lines.size && isTableSeparator(lines[i + 1]))
            ) break
            paraLines.add(lines[i])
            i++
        }
        blocks.add(MdBlock.Paragraph(paraLines.joinToString("\n")))
    }

    return blocks
}

private fun isTableSeparator(line: String): Boolean {
    val t = line.trim()
    return t.startsWith("|") && t.contains("---")
}

private fun splitTableRow(row: String): List<String> =
    row.trim().trim('|').split('|').map { it.trim() }

private fun prettifyInlineMath(text: String): String =
    text.replace(Regex("\\$([^$\n]+)\\$")) { match ->
        prettifyLatex(match.groupValues[1])
    }

private fun prettifyLatex(expr: String): String {
    return expr
        .replace(Regex("\\\\frac\\{([^}]+)\\}\\{([^}]+)\\}"), "($1)/($2)")
        .replace(Regex("\\\\sqrt\\{([^}]+)\\}"), "√($1)")
        .replace("\\sum", "∑")
        .replace("\\int", "∫")
        .replace("\\prod", "∏")
        .replace("\\infty", "∞")
        .replace("\\alpha", "α")
        .replace("\\beta", "β")
        .replace("\\gamma", "γ")
        .replace("\\delta", "δ")
        .replace("\\theta", "θ")
        .replace("\\lambda", "λ")
        .replace("\\pi", "π")
        .replace("\\sigma", "σ")
        .replace("\\Omega", "Ω")
        .replace("\\times", "×")
        .replace("\\cdot", "·")
        .replace("\\pm", "±")
        .replace("\\leq", "≤")
        .replace("\\geq", "≥")
        .replace("\\neq", "≠")
        .replace("\\approx", "≈")
        .replace("\\rightarrow", "→")
        .replace("\\Rightarrow", "⇒")
        .replace("^2", "²")
        .replace("^3", "³")
        .trim()
}
