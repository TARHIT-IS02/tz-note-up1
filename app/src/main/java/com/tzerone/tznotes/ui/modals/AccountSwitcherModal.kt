package com.tzerone.tznotes.ui.modals

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.SavedAccount
import com.tzerone.tznotes.ui.components.AccountAvatar
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.state.AuthUiState
import com.tzerone.tznotes.ui.theme.TzColors

@Composable
fun AccountSwitcherModal(
    isOpen: Boolean,
    authState: AuthUiState,
    savedAccounts: List<SavedAccount>,
    isOnline: Boolean,
    getNoteCountForAccount: (String) -> Int,
    onSwitchAccount: (SavedAccount) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (SavedAccount) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = isOpen,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(140))
    ) {
        BackHandler(enabled = true) { onDismiss() }

        val activeUid = authState.uid.orEmpty()
        val displayAccounts = remember(savedAccounts, authState) {
            if (savedAccounts.any { it.uid == activeUid } || activeUid.isBlank()) {
                savedAccounts
            } else {
                listOf(
                    SavedAccount(
                        uid = activeUid,
                        displayName = authState.displayName.orEmpty(),
                        email = authState.email.orEmpty(),
                        photoUrl = authState.photoUrl.orEmpty(),
                        lastActiveAt = System.currentTimeMillis()
                    )
                ) + savedAccounts
            }
        }
        val activeAccount = remember(displayAccounts, activeUid, authState) {
            displayAccounts.firstOrNull { it.uid == activeUid } ?: SavedAccount(
                uid = activeUid,
                displayName = authState.displayName.orEmpty(),
                email = authState.email.orEmpty(),
                photoUrl = authState.photoUrl.orEmpty()
            )
        }
        val otherAccounts = remember(displayAccounts, activeUid) {
            displayAccounts.filterNot { it.uid == activeUid }
        }

        var accountsExpanded by remember(isOpen) { mutableStateOf(true) }
        val chevronRotation by animateFloatAsState(
            targetValue = if (accountsExpanded) 180f else 0f,
            animationSpec = tween(180),
            label = "accountChevronRot"
        )

        val activeName = activeAccount.displayName.ifBlank { activeAccount.email }.ifBlank { "Google Account" }
        val activeEmail = activeAccount.email.ifBlank { "Signed in on device" }
        val activeNoteCount = remember(activeAccount.uid, isOpen) {
            if (activeAccount.uid.isNotBlank()) getNoteCountForAccount(activeAccount.uid) else 0
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TzColors.OverlayScrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .shadow(24.dp, RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp))
                    .background(TzColors.ModalBg)
                    .border(1.dp, TzColors.ModalBorder, RoundedCornerShape(26.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Google Keep-style top header row: centered active email + close X on right
                Box(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = activeEmail,
                        color = TzColors.TextMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 42.dp)
                    )
                    TzIconButton(
                        onClick = onDismiss,
                        size = 34.dp,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .testTag("account_switcher_close")
                    ) {
                        TzIcons.Close(modifier = Modifier.size(18.dp), tint = TzColors.Text)
                    }
                }

                // Active Profile Card with Profile Avatar on left & Dropdown Chevron beside it
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(TzColors.Card)
                        .border(1.dp, TzColors.CardBorder, RoundedCornerShape(20.dp))
                        .clickable { accountsExpanded = !accountsExpanded }
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                        .testTag("active_account_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AccountAvatar(
                        photoUrl = activeAccount.photoUrl.ifBlank { null },
                        displayName = activeName,
                        email = activeEmail,
                        modifier = Modifier.size(48.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = activeName,
                            color = TzColors.Text,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeEmail,
                            color = TzColors.TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$activeNoteCount note${if (activeNoteCount == 1) "" else "s"} · " +
                                if (isOnline && !authState.isOfflineSession) "Synced" else "Offline ready",
                            color = TzColors.AccentStrong,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Expand/collapse dropdown chevron positioned neatly beside active profile
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(TzColors.SubtleSurface)
                            .border(1.dp, TzColors.CardBorder, CircleShape)
                            .clickable { accountsExpanded = !accountsExpanded }
                            .semantics {
                                contentDescription = if (accountsExpanded) "Collapse accounts" else "Expand accounts"
                            }
                            .testTag("account_expand_chevron"),
                        contentAlignment = Alignment.Center
                    ) {
                        TzIcons.ChevronDown(
                            modifier = Modifier
                                .size(15.dp)
                                .graphicsLayer { rotationZ = chevronRotation },
                            tint = TzColors.Text
                        )
                    }
                }

                // Expandable saved accounts list + Add account + Sign out
                AnimatedVisibility(
                    visible = accountsExpanded,
                    enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(180))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (otherAccounts.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(TzColors.SubtleSurface)
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = "Add another Google account below to switch between accounts anytime without signing in again.",
                                        color = TzColors.TextMuted,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            } else {
                                otherAccounts.forEach { acc ->
                                    val name = acc.displayName.ifBlank { acc.email }.ifBlank { "Google Account" }
                                    val email = acc.email.ifBlank { acc.uid }
                                    val noteCount = remember(acc.uid, isOpen) { getNoteCountForAccount(acc.uid) }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(TzColors.Card)
                                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(14.dp))
                                            .clickable(enabled = !authState.isSigningIn) {
                                                onSwitchAccount(acc)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AccountAvatar(
                                            photoUrl = acc.photoUrl.ifBlank { null },
                                            displayName = name,
                                            email = email,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(1.dp)
                                        ) {
                                            Text(
                                                text = name,
                                                color = TzColors.Text,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = email,
                                                color = TzColors.TextMuted,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "$noteCount note${if (noteCount == 1) "" else "s"} cached",
                                                color = TzColors.TextFaint,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                        TzIconButton(
                                            onClick = { onRemoveAccount(acc) },
                                            size = 30.dp
                                        ) {
                                            TzIcons.Close(
                                                modifier = Modifier.size(14.dp),
                                                tint = TzColors.TextFaint
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)

                        // + Add another account (triggers fresh Google Sign-In prompt)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(TzColors.Card)
                                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(14.dp))
                                .clickable(enabled = !authState.isSigningIn, onClick = onAddAccount)
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                                .testTag("add_another_account_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(TzColors.AccentWash),
                                contentAlignment = Alignment.Center
                            ) {
                                if (authState.isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = TzColors.AccentStrong
                                    )
                                } else {
                                    TzIcons.Plus(
                                        modifier = Modifier.size(16.dp),
                                        tint = TzColors.AccentStrong
                                    )
                                }
                            }
                            Text(
                                text = if (authState.isSigningIn) "Connecting Google account…" else "Add another account",
                                color = TzColors.Text,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Sign out button (high-contrast, crisp readability in light & dark themes)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(TzColors.DangerWash)
                                .border(1.2.dp, TzColors.Danger.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .clickable(enabled = !authState.isSigningIn, onClick = onSignOut)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("sign_out_account_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            TzIcons.Back(
                                modifier = Modifier.size(16.dp),
                                tint = TzColors.Danger
                            )
                            Text(
                                text = "Sign out of current account",
                                color = TzColors.Danger,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
