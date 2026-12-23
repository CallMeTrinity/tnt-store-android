package fr.antoninpamart.tntstore.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import fr.antoninpamart.tntstore.ui.theme.Blaze400
import fr.antoninpamart.tntstore.ui.theme.Coal100

/** Les seuls éléments Markdown utiles à des notes de version. */
sealed interface Block {
    data class Heading(val text: String) : Block
    data class Bullet(val text: String) : Block
    data class Paragraph(val text: String) : Block
    data object Rule : Block
}

private val heading = Regex("""#{1,6}\s+(.+)""")
private val bullet = Regex("""\s*[-*+]\s+(.+)""")
private val rule = Regex("""\s*([-*_])(\s*\1){2,}\s*""")

fun parseMarkdown(text: String): List<Block> {
    val blocks = mutableListOf<Block>()
    var continues = false // la ligne prolonge-t-elle le bloc précédent ?
    for (line in text.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "").lines()) {
        val previous = blocks.lastOrNull()
        when {
            line.isBlank() -> continues = false
            rule.matches(line) -> { blocks += Block.Rule; continues = false }
            heading.matches(line) -> {
                blocks += Block.Heading(heading.matchEntire(line)!!.groupValues[1].trim())
                continues = false
            }
            bullet.matches(line) -> {
                blocks += Block.Bullet(bullet.matchEntire(line)!!.groupValues[1].trim())
                continues = true
            }
            continues && previous is Block.Bullet ->
                blocks[blocks.lastIndex] = Block.Bullet("${previous.text} ${line.trim()}")
            continues && previous is Block.Paragraph ->
                blocks[blocks.lastIndex] = Block.Paragraph("${previous.text} ${line.trim()}")
            else -> { blocks += Block.Paragraph(line.trim()); continues = true }
        }
    }
    return blocks
}

private val inline = Regex("""\*\*(.+?)\*\*|`([^`]+)`|\[([^]]+)]\((https?://[^)\s]+)\)|(https?://[^\s)]+)""")

private fun inlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    val linkStyle = TextLinkStyles(SpanStyle(color = Blaze400))
    var position = 0
    for (match in inline.findAll(text)) {
        append(text.substring(position, match.range.first))
        val (bold, code, label, url, bareUrl) = match.destructured
        when {
            bold.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Coal100)) { append(bold) }
            code.isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(code) }
            url.isNotEmpty() -> withLink(LinkAnnotation.Url(url, linkStyle)) { append(label) }
            else -> withLink(LinkAnnotation.Url(bareUrl, linkStyle)) { append(bareUrl) }
        }
        position = match.range.last + 1
    }
    append(text.substring(position))
}

@Composable
fun Markdown(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseMarkdown(text) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is Block.Heading -> Text(
                    inlineMarkdown(block.text),
                    style = MaterialTheme.typography.titleMedium,
                    color = Coal100,
                )
                is Block.Bullet -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("▪", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                    Text(inlineMarkdown(block.text), style = MaterialTheme.typography.bodyMedium)
                }
                is Block.Paragraph -> Text(inlineMarkdown(block.text), style = MaterialTheme.typography.bodyMedium)
                Block.Rule -> HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}
