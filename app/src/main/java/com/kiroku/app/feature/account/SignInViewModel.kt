package com.kiroku.app.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.common.toUiError
import com.kiroku.app.data.repository.AccountRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SignInUiState(
    val isSigningIn: Boolean = false,
    val isSignedIn: Boolean = false,
    val error: UiError? = null,
)

class SignInViewModel(
    private val accountRepository: AccountRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SignInUiState())

    val uiState: StateFlow<SignInUiState> = mutableState.asStateFlow()

    /** The password is passed on and never becomes part of the state. */
    fun signIn(
        username: String,
        password: String,
    ) {
        if (uiState.value.isSigningIn || username.isBlank() || password.isEmpty()) return
        mutableState.value = SignInUiState(isSigningIn = true)
        viewModelScope.launch {
            mutableState.value =
                try {
                    accountRepository.signIn(username, password)
                    SignInUiState(isSignedIn = true)
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Throwable) {
                    SignInUiState(error = failure.toUiError())
                }
        }
    }
}
