package com.tzerone.tznotes

import com.tzerone.tznotes.domain.AiTextFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class AiTextFormatterTest {

    @Test
    fun cleanAIText_stripsPreamblesOutrosMarkdownAndNormalizesBullets() {
        val raw = """
            Sure, here's a clean summary for you:

            ## Key Features
            - **Fast Sync**: Uses [Firestore](https://firebase.google.com) with `IndexedDB`
            * *Offline Mode*: Works anywhere
            1) Export to PDF

            ---
            Let me know if you'd like anything else!
        """.trimIndent()

        val expected = """
            Key Features

            • Fast Sync: Uses Firestore (https://firebase.google.com) with IndexedDB
            • Offline Mode: Works anywhere
            1. Export to PDF
        """.trimIndent()

        assertEquals(expected, AiTextFormatter.cleanAIText(raw))
    }

    @Test
    fun cleanAIText_fixesBrokenSkippedAndOffsetNumberedLists() {
        val skipped = """
            1. Prepare environment
            2. Install dependencies
            3. Configure secrets
            10. Build release bundle
            12. Run smoke checks
            14. Verify offline sync
            15. Publish update
            16. Notify team
        """.trimIndent()

        val expectedSkipped = """
            1. Prepare environment
            2. Install dependencies
            3. Configure secrets
            4. Build release bundle
            5. Run smoke checks
            6. Verify offline sync
            7. Publish update
            8. Notify team
        """.trimIndent()

        assertEquals(expectedSkipped, AiTextFormatter.cleanAIText(skipped))

        val offsetStart = """
            17. Open settings
            18. Choose account
            19. Confirm switch
            20. Review notes
        """.trimIndent()

        val expectedOffset = """
            1. Open settings
            2. Choose account
            3. Confirm switch
            4. Review notes
        """.trimIndent()

        assertEquals(expectedOffset, AiTextFormatter.cleanAIText(offsetStart))
    }

    @Test
    fun cleanAIText_stripsMultiLineConversationalWrappersAndCodeFences() {
        val raw = """
            ```markdown
            Got it! I'd be happy to help with that.

            Here is your instruction:

            1. Back up the database first.
            5. Restart the service cleanly.

            Hope this helps!
            Let me know if you need any further changes.
            ```
        """.trimIndent()

        val expected = """
            1. Back up the database first.
            2. Restart the service cleanly.
        """.trimIndent()

        assertEquals(expected, AiTextFormatter.cleanAIText(raw))
    }

    @Test
    fun stripInlineMarkdown_removesFormatting() {
        val input = "**Bold** and *italic* with ~~strike~~ and `code`"
        assertEquals("Bold and italic with strike and code", AiTextFormatter.stripInlineMarkdown(input))
    }
}
