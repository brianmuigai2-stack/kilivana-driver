package com.example.kilivana_driver.ui.screens.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kilivana_driver.data.network.AuthRepository
import com.example.kilivana_driver.data.network.DRIVER_ROLE
import com.example.kilivana_driver.data.network.INSPECTOR_ROLE
import com.example.kilivana_driver.data.network.SessionPreferences
import com.example.kilivana_driver.data.network.SessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val rememberMe: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isLoggedIn: Boolean = false,
    val isForgotPasswordDialogVisible: Boolean = false,
    val forgotPasswordEmail: String = "",
    val isForgotPasswordLoading: Boolean = false,
    val forgotPasswordMessage: String? = null,
    val forgotPasswordError: String? = null,
    val isResetPasswordDialogVisible: Boolean = false,
    val resetToken: String = "",
    val newPassword: String = "",
    val confirmNewPassword: String = "",
    val isResetPasswordLoading: Boolean = false,
    val resetPasswordMessage: String? = null,
    val resetPasswordError: String? = null
)

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val authRepository = AuthRepository(
        preferences = SessionPreferences(getApplication()),
        allowedRoles = setOf(DRIVER_ROLE, INSPECTOR_ROLE),
        restoreAllowedRoles = setOf(DRIVER_ROLE, INSPECTOR_ROLE)
    )

    /** False while we're still checking for a remembered session on startup. */
    val restoreComplete: StateFlow<Boolean> get() = authRepository.restoreComplete

    /**
     * Whether anyone is signed in, derived from the session itself rather than
     * a local flag, so a restored session counts the same as a fresh login.
     */
    val isSignedIn: StateFlow<Boolean> = SessionStore.currentUser
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        // Check for a remembered session before showing the login screen, so a
        // driver who ticked the box lands straight on the dashboard.
        viewModelScope.launch { authRepository.restoreSession() }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value.trim(), errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onLogout() {
        viewModelScope.launch { authRepository.logout() }
        _uiState.update { LoginUiState() }
    }

    fun onRememberMeChange(value: Boolean) {
        _uiState.update { it.copy(rememberMe = value) }
    }

    fun onForgotPasswordClick() {
        _uiState.update {
            it.copy(
                isForgotPasswordDialogVisible = true,
                forgotPasswordEmail = it.email,
                forgotPasswordMessage = null,
                forgotPasswordError = null
            )
        }
    }

    fun onForgotPasswordEmailChange(value: String) {
        _uiState.update {
            it.copy(
                forgotPasswordEmail = value,
                forgotPasswordMessage = null,
                forgotPasswordError = null
            )
        }
    }

    fun onForgotPasswordDismiss() {
        if (!_uiState.value.isForgotPasswordLoading) {
            _uiState.update {
                it.copy(
                    isForgotPasswordDialogVisible = false,
                    forgotPasswordMessage = null,
                    forgotPasswordError = null
                )
            }
        }
    }

    fun onForgotPasswordSubmit() {
        val email = _uiState.value.forgotPasswordEmail.trim()
        if (_uiState.value.isForgotPasswordLoading) return

        if (email.isBlank() || !email.contains("@") || !email.substringAfter("@").contains(".")) {
            _uiState.update { it.copy(forgotPasswordError = "Enter a valid email address") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isForgotPasswordLoading = true,
                    forgotPasswordMessage = null,
                    forgotPasswordError = null
                )
            }

            val result = authRepository.forgotPassword(email)
            _uiState.update {
                result.fold(
                    onSuccess = { message ->
                        it.copy(
                            isForgotPasswordLoading = false,
                            forgotPasswordMessage = message
                        )
                    },
                    onFailure = { error ->
                        it.copy(
                            isForgotPasswordLoading = false,
                            forgotPasswordError = error.message ?: "Couldn't reach the backend"
                        )
                    }
                )
            }
        }
    }

    fun onOpenResetPassword() {
        _uiState.update {
            it.copy(
                isForgotPasswordDialogVisible = false,
                isResetPasswordDialogVisible = true,
                resetToken = "",
                newPassword = "",
                confirmNewPassword = "",
                resetPasswordMessage = null,
                resetPasswordError = null
            )
        }
    }

    fun onResetTokenChange(value: String) {
        _uiState.update { it.copy(resetToken = value, resetPasswordError = null) }
    }

    fun onNewPasswordChange(value: String) {
        _uiState.update { it.copy(newPassword = value, resetPasswordError = null) }
    }

    fun onConfirmNewPasswordChange(value: String) {
        _uiState.update { it.copy(confirmNewPassword = value, resetPasswordError = null) }
    }

    fun onResetPasswordDismiss() {
        if (!_uiState.value.isResetPasswordLoading) {
            _uiState.update {
                it.copy(
                    isResetPasswordDialogVisible = false,
                    resetPasswordMessage = null,
                    resetPasswordError = null,
                    resetToken = "",
                    newPassword = "",
                    confirmNewPassword = ""
                )
            }
        }
    }

    fun onResetPasswordSubmit() {
        val state = _uiState.value
        if (state.isResetPasswordLoading || state.resetPasswordMessage != null) return
        val validationError = when {
            state.resetToken.isBlank() -> "Enter the reset token from your email."
            state.newPassword.length < 8 -> "Use a password with at least 8 characters."
            state.newPassword != state.confirmNewPassword -> "The passwords do not match."
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(resetPasswordError = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isResetPasswordLoading = true, resetPasswordError = null)
            }
            val result = authRepository.resetPassword(state.resetToken, state.newPassword)
            _uiState.update {
                result.fold(
                    onSuccess = { message ->
                        it.copy(
                            isResetPasswordLoading = false,
                            resetPasswordMessage = message,
                            newPassword = "",
                            confirmNewPassword = ""
                        )
                    },
                    onFailure = { error ->
                        it.copy(
                            isResetPasswordLoading = false,
                            resetPasswordError = error.message ?: "Couldn't reach the backend"
                        )
                    }
                )
            }
        }
    }

    fun onLoginClick() {
        val state = _uiState.value
        if (state.isLoading) return

        val validationError = when {
            state.email.isBlank() -> "Enter your email address"
            !state.email.contains("@") || !state.email.substringAfter("@").contains(".") ->
                "Enter a valid email address"
            state.password.isBlank() -> "Enter your password"
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val result = authRepository.login(
                email = state.email,
                password = state.password,
                rememberMe = state.rememberMe
            )

            _uiState.update {
                result.fold(
                    onSuccess = { _ ->
                        it.copy(
                            isLoading = false,
                            isLoggedIn = true,
                            password = ""
                        )
                    },
                    onFailure = { e ->
                        it.copy(
                            isLoading = false,
                            errorMessage = e.message ?: "Couldn't reach the backend"
                        )
                    }
                )
            }
        }
    }
}
