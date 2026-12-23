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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.designsystem.BarButton
import com.kiroku.app.core.designsystem.MainButton
import com.kiroku.app.core.designsystem.PAGE_PADDING
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.QuietText
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.messageRes
import com.kiroku.app.core.designsystem.raisedFieldColors

@Composable
fun SignInScreen(
    state: SignInUiState,
    onSignIn: (username: String, password: String) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val username = rememberTextFieldState()
    // Not saveable: a password must not be written into the saved screen state.
    val password = remember { TextFieldState() }
    val canSignIn = !state.isSigningIn && username.text.isNotBlank() && password.text.isNotEmpty()
    val submit = { if (canSignIn) onSignIn(username.text.toString(), password.text.toString()) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.sign_in_title),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        Box(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .imePadding()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_PADDING, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(text = stringResource(R.string.sign_in_explanation), style = MaterialTheme.typography.bodyLarge)
                TextField(
                    state = username,
                    modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Username },
                    enabled = !state.isSigningIn,
                    label = { Text(stringResource(R.string.sign_in_username)) },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    shape = MaterialTheme.shapes.large,
                    colors = raisedFieldColors(),
                )
                PasswordField(
                    password = password,
                    isEnabled = !state.isSigningIn,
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
                MainButton(
                    text = stringResource(R.string.action_sign_in),
                    onClick = { submit() },
                    modifier = Modifier.fillMaxWidth(),
                    isEnabled = canSignIn,
                    isBusy = state.isSigningIn,
                )
                QuietText(stringResource(R.string.sign_in_privacy))
                RegisterLink()
            }
        }
    }
}

@Composable
private fun PasswordField(
    password: TextFieldState,
    isEnabled: Boolean,
    onSubmit: () -> Unit,
) {
    var isVisible by remember { mutableStateOf(false) }
    SecureTextField(
        state = password,
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
        enabled = isEnabled,
        label = { Text(stringResource(R.string.sign_in_password)) },
        trailingIcon = {
            BarButton(
                iconRes = if (isVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                label =
                stringResource(if (isVisible) R.string.sign_in_hide_password else R.string.sign_in_show_password),
                onClick = { isVisible = !isVisible },
            )
        },
        textObfuscationMode = if (isVisible) TextObfuscationMode.Visible else TextObfuscationMode.System,
        keyboardOptions =
        KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        ),
        onKeyboardAction = { onSubmit() },
        shape = MaterialTheme.shapes.large,
        colors = raisedFieldColors(),
    )
}

@Composable
private fun RegisterLink() {
    val uriHandler = LocalUriHandler.current
    // The API cannot create accounts, so this leads to the website. A device
    // without a browser must not crash the app.
    TextButton(
        onClick = { runCatching { uriHandler.openUri(WEBSITE_URL) } },
        shapes = ButtonDefaults.shapes(),
    ) {
        Text(stringResource(R.string.sign_in_register))
    }
}

private const val WEBSITE_URL = "https://www.mangaupdates.com"
