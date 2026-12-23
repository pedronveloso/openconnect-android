package net.openconnect_vpn.android.ui.components

import androidx.annotation.ArrayRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R

/** A row with a title and what it is set to, which does something when tapped. */
@Composable
fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    enabled: Boolean = true,
    content: @Composable (() -> Unit)? = null,
) {
    ListItem(
        supportingContent = supportingText?.let { { Text(it) } },
        trailingContent = content,
        colors = rowColors(),
        contentPadding = RowContentPadding,
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clickable(enabled = enabled, onClick = onClick),
    ) { Text(title) }
}

private const val DISABLED_ALPHA = 0.38f

/**
 * A text setting, edited in a dialog. A [secret] is never shown: the row says
 * whether there is one, and the dialog starts empty.
 */
@Composable
fun TextSettingRow(
    title: String,
    value: String,
    onSave: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    enabled: Boolean = true,
    secret: Boolean = false,
    required: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    ActionRow(
        title = title,
        supportingText = when {
            value.isEmpty() -> stringResource(R.string.not_set)
            secret -> stringResource(R.string.stored)
            else -> value
        },
        enabled = enabled,
        onClick = { editing = true },
        modifier = modifier,
    )
    if (editing) {
        var text by remember { mutableStateOf(if (secret) "" else value) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hint?.let { Text(it) }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, autoCorrectEnabled = false),
                        visualTransformation =
                        if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !required || text.isNotBlank(),
                    onClick = {
                        editing = false
                        onSave(text.trim())
                    },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** One of a few values, picked in a dialog. */
@Composable
fun ChoiceRow(
    title: String,
    @ArrayRes labelsRes: Int,
    @ArrayRes valuesRes: Int,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labels = stringArrayResource(labelsRes)
    val values = stringArrayResource(valuesRes)
    var choosing by rememberSaveable { mutableStateOf(false) }
    ActionRow(
        title = title,
        supportingText = labels.getOrNull(values.indexOf(selected)),
        onClick = { choosing = true },
        modifier = modifier,
    )
    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(title) },
            text = {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .selectableGroup(),
                ) {
                    values.forEachIndexed { index, value ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(selected = value == selected, role = Role.RadioButton) {
                                    choosing = false
                                    onSelect(value)
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = value == selected, onClick = null)
                            Text(labels[index])
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
