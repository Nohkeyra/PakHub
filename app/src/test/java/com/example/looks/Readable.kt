package com.example.looks

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals

/** The smallest side of something to press, as it is seen. Compose itself enlarges the touch area to 48 dp. */
private const val SMALLEST = 32

/**
 * What TalkBack and large text need from every page on the screen: whatever can be pressed has a name and a role,
 * no word is cut in the middle, no button loses part of its text, and nothing stands outside the screen.
 */
fun ComposeTestRule.assertReadable(page: String) {
    val whole = onAllNodes(isRoot()).fetchSemanticsNodes()
    val parts = onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
    val found = whole.flatMap { it.all() }.flatMap { it.problems() } + parts.flatMap { root -> root.all().flatMap { it.textProblems(root) } }
    assertEquals(page, "", found.distinct().joinToString("\n"))
}

private fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }

private val SemanticsNode.spoken: String
    get() = (
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text)
        ).joinToString(" ").trim()

private val SemanticsNode.place get() = "\"$spoken\" ${config.getOrNull(SemanticsProperties.TestTag).orEmpty()} ${boundsInRoot}"

private fun SemanticsNode.problems(): List<String> {
    if (SemanticsActions.OnClick !in config || size.width == 0) return emptyList()
    val density = layoutInfo.density.density
    val isChoice = SemanticsProperties.ToggleableState in config || SemanticsProperties.Selected in config
    return listOfNotNull(
        "has no name: $place".takeIf { spoken.isEmpty() },
        "does not say what it is: $place".takeIf { isChoice && SemanticsProperties.Role !in config },
        "is too small to press: $place".takeIf { minOf(size.width, size.height) / density < SMALLEST },
    )
}

private fun SemanticsNode.textProblems(root: SemanticsNode): List<String> {
    val layouts = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
    val layout = layouts.firstOrNull() ?: return emptyList()
    val text = layout.layoutInput.text.text
    val ends = (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
    val scrollsSideways = generateSequence(this) { it.parent }.any { SemanticsProperties.HorizontalScrollAxisRange in it.config }
    // A row that opens an order may shorten a name: the whole name stands on the page behind it. A button may not.
    val isButton = generateSequence(this) { it.parent }.firstOrNull { SemanticsActions.OnClick in it.config }
        ?.let { button -> button.all().count { SemanticsProperties.Text in it.config } == 1 } == true
    val isTitle = SemanticsProperties.Heading in config
    return listOfNotNull(
        "is cut inside a word: \"$text\"".takeIf { ends.any { it in 1 until text.length && text[it - 1].isLetter() && text[it].isLetter() } },
        "loses part of its text: \"$text\"".takeIf { (isButton || isTitle) && layout.isCut },
        "stands outside the screen: \"$text\" $boundsInRoot".takeIf {
            !scrollsSideways && (positionInRoot.x < -1 || positionInRoot.x + size.width > root.size.width + 1)
        },
    )
}

/** `hasVisualOverflow` also counts fractions of a pixel, which nobody sees. */
private val TextLayoutResult.isCut: Boolean
    get() = multiParagraph.didExceedMaxLines || (0 until lineCount).any { isLineEllipsized(it) || getLineRight(it) - getLineLeft(it) > size.width + 2 } ||
        multiParagraph.height > size.height + 2
