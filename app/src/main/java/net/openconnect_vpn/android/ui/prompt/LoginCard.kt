package net.openconnect_vpn.android.ui.prompt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.LoginField
import net.openconnect_vpn.android.data.LoginResponder
import net.openconnect_vpn.android.data.LoginSelect
import net.openconnect_vpn.android.data.Prompt
import net.openconnect_vpn.android.ui.theme.AppPreviews
import net.openconnect_vpn.android.ui.theme.AppTheme

/** The server's login form, in the place of the status card. */
@Composable
fun LoginCard(prompt: Prompt.Login, modifier: Modifier = Modifier) {
    val responder = prompt.responder
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(painterResource(R.drawable.ic_lock), contentDescription = null, Modifier.size(32.dp))
                Text(
                    stringResource(R.string.login_title, prompt.profileName),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
            }
            prompt.banner?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            prompt.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            prompt.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            prompt.selects.forEach { SelectField(it, onChoose = { index -> responder.choose(it.id, index) }) }
            prompt.fields.forEachIndexed { index, field ->
                TextInput(
                    field = field,
                    last = index == prompt.fields.lastIndex,
                    onChange = { responder.edit(field.id, it) },
                    onDone = responder::submit,
                )
            }
            prompt.savePassword?.let { save ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = save, role = Role.Switch, onValueChange = responder::setSavePassword),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.save_password), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = save, onCheckedChange = null)
                }
            }
            Button(onClick = responder::submit, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.connect))
            }
            TextButton(onClick = responder::cancel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
}

@Composable
private fun TextInput(
    field: LoginField,
    last: Boolean,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var value by remember(field.id) { mutableStateOf(field.value) }
    var shown by remember(field.id) { mutableStateOf(false) }
    val username = field.name == "username"
    val label = when (field.id) {
        "held-password" -> stringResource(R.string.password)
        else -> field.label
    }
    OutlinedTextField(
        value = value,
        onValueChange = {
            value = it
            onChange(it)
        },
        label = { Text(label) },
        singleLine = true,
        leadingIcon = {
            Icon(painterResource(if (field.secret) R.drawable.ic_lock else R.drawable.ic_person), null)
        },
        trailingIcon = if (field.secret) {
            {
                IconButton(onClick = { shown = !shown }) {
                    Icon(
                        painterResource(if (shown) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                        stringResource(if (shown) R.string.hide_password else R.string.show_password),
                    )
                }
            }
        } else {
            null
        },
        visualTransformation =
        if (field.secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                field.secret && field.numeric -> KeyboardType.NumberPassword
                field.secret -> KeyboardType.Password
                field.numeric -> KeyboardType.Number
                else -> KeyboardType.Email
            },
            autoCorrectEnabled = false,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                if (username) contentType = ContentType.Username
                if (field.secret && field.name == "password") contentType = ContentType.Password
            },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectField(select: LoginSelect, onChoose: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = select.choices.getOrElse(select.selected) { "" },
            onValueChange = {},
            readOnly = true,
            label = { Text(select.label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            select.choices.forEachIndexed { index, choice ->
                DropdownMenuItem(
                    text = { Text(choice) },
                    onClick = {
                        expanded = false
                        onChoose(index)
                    },
                )
            }
        }
    }
}

private object NoResponder : LoginResponder {
    override fun edit(id: String, value: String) = Unit
    override fun choose(id: String, index: Int) = Unit
    override fun setSavePassword(save: Boolean) = Unit
    override fun submit() = Unit
    override fun cancel() = Unit
}

@AppPreviews
@Composable
private fun LoginCardPreview() {
    AppTheme {
        Surface {
            LoginCard(
                Prompt.Login(
                    profileName = "Work",
                    fields = listOf(
                        LoginField("0", "Username", "jane", secret = false, name = "username"),
                        LoginField("1", "Password", "secret", secret = true, name = "password"),
                    ),
                    selects = listOf(LoginSelect("2", "GROUP", listOf("Employees", "Contractors"), 0)),
                    savePassword = true,
                    message = "Please enter your username and password.",
                    error = "Login failed.",
                    responder = NoResponder,
                ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
