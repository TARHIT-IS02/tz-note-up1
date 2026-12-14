package com.tzerone.tznotes.ui.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.ui.components.TzTextButton
import com.tzerone.tznotes.ui.state.ConfirmDialogState
import com.tzerone.tznotes.ui.theme.TzColors

@Composable
fun TzConfirmDialog(
    state: ConfirmDialogState?,
    onDismiss: () -> Unit
) {
    if (state == null) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TzColors.OverlayScrim)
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
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(TzColors.BgElevated)
                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(22.dp)
        ) {
            Text(
                text = state.message,
                color = TzColors.Text,
                fontSize = 14.5.sp,
                lineHeight = 21.75.sp,
                modifier = Modifier.padding(bottom = 18.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
            ) {
                TzTextButton(
                    text = "Cancel",
                    onClick = onDismiss
                )
                TzTextButton(
                    text = state.confirmLabel,
                    isDanger = state.isDanger,
                    isPrimary = !state.isDanger,
                    onClick = {
                        onDismiss()
                        state.onConfirm()
                    }
                )
            }
        }
    }
}
