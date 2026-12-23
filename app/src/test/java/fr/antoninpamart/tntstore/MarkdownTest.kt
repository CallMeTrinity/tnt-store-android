package fr.antoninpamart.tntstore

import fr.antoninpamart.tntstore.ui.Block
import fr.antoninpamart.tntstore.ui.parseMarkdown
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTest {
    @Test
    fun `decoupe des notes de version`() = assertEquals(
        listOf(
            Block.Heading("Ajouts"),
            Block.Bullet("premier point sur deux lignes"),
            Block.Bullet("second"),
            Block.Rule,
            Block.Paragraph("Un texte coupé."),
        ),
        parseMarkdown("### Ajouts\n\n- premier point\n  sur deux lignes\n* second\n\n---\n\nUn texte\r\ncoupé.\n<!-- caché -->"),
    )
}
