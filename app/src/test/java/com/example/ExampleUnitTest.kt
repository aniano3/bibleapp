package com.example

import com.example.domain.MarkdownBlock
import com.example.domain.MarkdownParser
import com.example.domain.TableAlign
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun gfmTable_parsesHeadersAlignmentsEscapedPipesAndTermination() {
    val md = """
      | Aspekt | Befund | Zahl |
      | :-- | :---: | --: |
      | Griechische Handschriften | In den ältesten Zeugen **fehlt** A \| B | 42 |
      | Byzantinischer Mehrheitstext | Erst spät bezeugt | 99 |
      ## Nächste Überschrift
    """.trimIndent()

    val blocks = MarkdownParser.parseBlocks(md)
    assertEquals(2, blocks.size)
    val table = blocks[0] as MarkdownBlock.TableBlock
    assertEquals(listOf("Aspekt", "Befund", "Zahl"), table.headers)
    assertEquals(listOf(TableAlign.LEFT, TableAlign.CENTER, TableAlign.RIGHT), table.alignments)
    assertEquals(2, table.rows.size)
    assertEquals(listOf("Griechische Handschriften", "In den ältesten Zeugen **fehlt** A | B", "42"), table.rows[0])
    assertEquals(listOf("Byzantinischer Mehrheitstext", "Erst spät bezeugt", "99"), table.rows[1])
    assertTrue(blocks[1] is MarkdownBlock.Heading)
  }
}
