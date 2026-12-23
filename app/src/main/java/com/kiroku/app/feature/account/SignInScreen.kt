package com.kiroku.app.feature.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.messageRes

@Composable
fun SignInScreen(
    state: SignInUiState,
    onSignIn: (username: String, password: String) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var username by rememberSaveable { mutableStateOf("") }
    // Not saveable: a password must not be written into the saved screen state.
    var password by remember { mutableStateOf("") }
    val canSignIn = !state.isSigningIn && username.isNotBlank() && password.isNotEmpty()
    val submit = { if (canSignIn) onSignIn(username, password) }

    Scaffold(
        modifier = modifier,
        topBar = { ScreenTopBar(title = stringResource(R.string.sign_in_title), onBack = onBack) },
    ) { contentPadding ->
        Box(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .imePadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(text = stringResource(R.string.sign_in_explanation), style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Username },
                    enabled = !state.isSigningIn,
                    label = { Text(stringResource(R.string.sign_in_username)) },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    singleLine = true,
                )
                PasswordField(
                    password = password,
                    isEnabled = !state.isSigningIn,
                    onPasswordChanged = { password = it },
                    onSubmit = { submit() },
                )
                state.error?.let { error ->
                    Text(
                        text =
                        stringResource(
                            if (error == UiError.AUTHENTICATION) R.string.sign_in_refused else error.messageRes,
                        ),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Button(
                    onClick = { submit() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = canSignIn,
                ) {
                    Text(stringResource(R.string.action_sign_in))
                }
                if (state.isSigningIn) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                QuietText(stringResource(R.string.sign_in_privacy))
                RegisterLink()
            }
        }
    }
}

@Composable
private fun PasswordField(
    password: String,
    isEnabled: Boolean,
    onPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    var isVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = password,
        onValueChange = onPasswordChanged,
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
        enabled = isEnabled,
        label = { Text(stringResource(R.string.sign_in_password)) },
        trailingIcon = {
            IconButton(onClick = { isVisible = !isVisible }) {
                Icon(
                    imageVector = if (isVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription =
                    stringResource(if (isVisible) R.string.sign_in_hide_password else R.string.sign_in_show_password),
                )
            }
        },
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions =
        KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        singleLine = true,
    )
}

@Composable
private fun RegisterLink() {
    val uriHandler = LocalUriHandler.current
    // The API cannot create accounts, so this leads to the website. A device
    // without a browser must not crash the app.
    TextButton(onClick = { runCatching { uriHandler.openUri(WEBSITE_URL) } }) {
        Text(stringResource(R.string.sign_in_register))
    }
}

private const val WEBSITE_URL = "https://www.mangaupdates.com"
