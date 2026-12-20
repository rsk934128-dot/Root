package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun QuickMemoCard(
    noteText: String,
    compact: Boolean,
    onSaveNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var dialogOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { dialogOpen = true }
            .testTag("quick_memo_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (noteText.isNotBlank()) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (compact) 14.dp else 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.StickyNote2,
                contentDescription = stringResource(R.string.section_quick_note),
                tint = if (noteText.isNotBlank()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = noteText.ifBlank { stringResource(R.string.quick_note_empty) },
                style = MaterialTheme.typography.bodyMedium,
                color = if (noteText.isNotBlank()) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { dialogOpen = true },
                modifier = Modifier.testTag("quick_memo_edit_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = stringResource(R.string.cd_rename_app),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (dialogOpen) {
        var draft by remember(noteText) { mutableStateOf(noteText) }
        AlertDialog(
            onDismissRequest = { dialogOpen = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.quick_note_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 280) draft = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_memo_input"),
                        minLines = 3,
                        maxLines = 6,
                        placeholder = {
                            Text(text = stringResource(R.string.quick_note_empty))
                        }
                    )
                    Text(
                        text = "${draft.length}/280",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        dialogOpen = false
                        onSaveNote(draft)
                    },
                    modifier = Modifier.testTag("quick_memo_save_btn")
                ) {
                    Text(text = stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                Row {
                    if (noteText.isNotBlank()) {
                        TextButton(
                            onClick = {
                                dialogOpen = false
                                onSaveNote("")
                            },
                            modifier = Modifier.testTag("quick_memo_clear_btn")
                        ) {
                            Text(text = stringResource(R.string.quick_note_clear))
                        }
                    }
                    TextButton(onClick = { dialogOpen = false }) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }
}
