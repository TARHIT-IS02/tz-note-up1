package com.tzerone.tznotes.ui.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.domain.SearchReplaceEngine
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.components.TzTextButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors

@Composable
fun SearchReplaceModal(
    isOpen: Boolean,
    noteBody: String,
    onSearch: (query: String, caseSensitive: Boolean, useRegex: Boolean, wrapAround: Boolean) -> Unit,
    onReplace: (query: String, replacement: String, caseSensitive: Boolean, useRegex: Boolean, wrapAround: Boolean) -> Unit,
    onReplaceAll: (query: String, replacement: String, caseSensitive: Boolean, useRegex: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    var query by remember(isOpen) { mutableStateOf("") }
    var replacement by remember(isOpen) { mutableStateOf("") }
    var caseSensitive by remember(isOpen) { mutableStateOf(false) }
    var useRegex by remember(isOpen) { mutableStateOf(false) }
    var wrapAround by remember(isOpen) { mutableStateOf(true) }

    val wordIndex = remember(noteBody, caseSensitive) {
        SearchReplaceEngine.buildWordFrequency(noteBody, caseSensitive)
    }
    val suggestions = remember(wordIndex, query, caseSensitive) {
        SearchReplaceEngine.filterSuggestions(wordIndex, query, caseSensitive)
    }
    val activeKey = if (caseSensitive) query.trim() else query.trim().lowercase()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TzColors.OverlayScrim)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(TzColors.BgElevated)
                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Find & Replace",
                    color = TzColors.Text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                TzIconButton(onClick = onDismiss, size = 36.dp) {
                    TzIcons.Close(modifier = Modifier.size(18.dp), tint = TzColors.Text)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModalSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search in note",
                    icon = { TzIcons.Search(modifier = Modifier.size(18.dp), tint = TzColors.TextMuted) }
                )

                if (suggestions.isNotEmpty()) {
                    val rowCount = suggestions.size.coerceAtMost(3)
                    LazyHorizontalGrid(
                        rows = GridCells.Fixed(rowCount),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((rowCount * 36 + (rowCount - 1) * 8 + 8).dp)
                    ) {
                        items(suggestions, key = { it.key }) { item ->
                            val isActive = item.key == activeKey
                            val chipTextColor = if (isActive) TzColors.OnAccent else TzColors.Text
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isActive) TzColors.Accent else TzColors.AccentWash)
                                    .border(
                                        1.dp,
                                        if (isActive) TzColors.Accent else TzColors.Accent.copy(alpha = 0.4f),
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable { query = item.word }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.word,
                                    color = chipTextColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (isActive) TzColors.OnAccent.copy(alpha = 0.22f)
                                            else TzColors.Accent.copy(alpha = 0.16f)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = item.count.toString(),
                                        color = chipTextColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                ModalSearchField(
                    value = replacement,
                    onValueChange = { replacement = it },
                    placeholder = "Replace with",
                    icon = { TzIcons.ReplaceDoc(modifier = Modifier.size(18.dp), tint = TzColors.TextMuted) }
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    SearchCheckboxRow(
                        label = "Case sensitive",
                        checked = caseSensitive,
                        onCheckedChange = { caseSensitive = it }
                    )
                    SearchCheckboxRow(
                        label = "Regular expression",
                        checked = useRegex,
                        onCheckedChange = { useRegex = it }
                    )
                    SearchCheckboxRow(
                        label = "Wrap around",
                        checked = wrapAround,
                        onCheckedChange = { wrapAround = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(thickness = 1.dp, color = TzColors.CardBorder)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val compactButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TzTextButton(
                        text = "Replace",
                        contentPadding = compactButtonPadding,
                        onClick = { onReplace(query, replacement, caseSensitive, useRegex, wrapAround) }
                    )
                    TzTextButton(
                        text = "Replace All",
                        contentPadding = compactButtonPadding,
                        onClick = { onReplaceAll(query, replacement, caseSensitive, useRegex) }
                    )
                }
                TzTextButton(
                    text = "Search",
                    isPrimary = true,
                    contentPadding = compactButtonPadding,
                    onClick = { onSearch(query, caseSensitive, useRegex, wrapAround) }
                )
            }
        }
    }
}

@Composable
private fun ModalSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(TzColors.Bg)
            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        icon()
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = TzColors.TextMuted,
                    fontSize = 15.sp
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = TzColors.Text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(TzColors.AccentStrong),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SearchCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 40.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (checked) TzColors.Accent else TzColors.Bg)
                .border(
                    width = 1.5.dp,
                    color = if (checked) TzColors.Accent else TzColors.CardBorder,
                    shape = RoundedCornerShape(5.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                TzIcons.Checkmark(modifier = Modifier.size(12.dp), tint = TzColors.OnAccent)
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            color = TzColors.Text,
            fontSize = 14.sp
        )
    }
}
