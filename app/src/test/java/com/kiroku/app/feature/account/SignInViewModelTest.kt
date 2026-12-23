package com.kiroku.app.feature.account

import com.kiroku.app.core.common.UiError
import com.kiroku.app.core.network.AppFailure
import com.kiroku.app.core.network.FailureKind
import com.kiroku.app.data.repository.AccountState
import com.kiroku.app.test.FakeAccountRepository
import com.kiroku.app.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val account = FakeAccountRepository(AccountState.SignedOut())

    @Test
    fun refusedPassword_canBeCorrected() = runTest {
        account.signInBlock = { throw AppFailure(FailureKind.AUTHENTICATION) }
        val viewModel = SignInViewModel(account)
        viewModel.signIn("reader", "")
        advanceUntilIdle()
        assertEquals(SignInUiState(), viewModel.uiState.value)

        viewModel.signIn("reader", "wrong")
        assertTrue(viewModel.uiState.value.isSigningIn)
        advanceUntilIdle()
        assertEquals(UiError.AUTHENTICATION, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isSignedIn)

        account.signInBlock = {}
        viewModel.signIn("reader", "right")
        advanceUntilIdle()
        assertEquals(SignInUiState(isSignedIn = true), viewModel.uiState.value)
    }
}
