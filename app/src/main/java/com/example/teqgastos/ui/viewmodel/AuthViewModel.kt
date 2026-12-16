package com.example.teqgastos.ui.viewmodel

import android.content.Context
import android.content.ContextWrapper
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.teqgastos.data.datastore.UserPreferences
import com.example.teqgastos.data.datastore.UserSession
import com.example.teqgastos.data.remote.RetrofitClient
import com.example.teqgastos.data.remote.api.AuthApiService
import com.example.teqgastos.data.remote.api.LoginRequest
import com.example.teqgastos.data.remote.api.LogoutRequest
import com.example.teqgastos.data.remote.api.RegisterRequest
import com.example.teqgastos.data.repository.TeqGastosRepository
import com.example.teqgastos.data.security.BiometricAuthManager
import com.example.teqgastos.data.security.TokenManager
import com.example.teqgastos.model.DemoAccountsCatalog
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.ui.components.RutValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Success(val session: UserSession) : AuthState()
    data class Error(val message: String) : AuthState()
}

class AuthViewModel(
    private val userPreferences: UserPreferences,
    private val tokenManager: TokenManager? = null,
    private val repository: TeqGastosRepository? = null,
    private val authApiService: AuthApiService = RetrofitClient.authApiService
) : ViewModel() {

    val userSession: StateFlow<UserSession> = userPreferences.userSessionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSession("Gerardo Galán", "17.482.913-K", UserRole.TECNICO)
    )

    val rememberUser: StateFlow<Boolean> = userPreferences.rememberUserFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val rememberedRut: StateFlow<String> = userPreferences.rememberedRutFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    fun resetAuthState() {
        _authState.value = AuthState.Idle
    }

    /**
     * Autenticación real de usuarios con credenciales (RUT chileno Módulo 11 y Contraseña).
     * Valida contra la API REST (`/api/v1/auth/login`) y, si no hay red, contra la tabla `usuarios`
     * cifrada con PBKDF2 en Room SQLite.
     */
    fun loginWithCredentials(rut: String, clave: String, rememberMe: Boolean = true) {
        val cleanRut = RutValidator.formatRut(rut.trim())
        val cleanClave = clave.trim()

        if (cleanRut.isBlank()) {
            _authState.value = AuthState.Error("Ingrese su RUT de usuario.")
            return
        }

        if (!RutValidator.isValid(cleanRut)) {
            _authState.value = AuthState.Error("RUT inválido. Verifique el número y dígito verificador.")
            return
        }

        if (cleanClave.isBlank()) {
            _authState.value = AuthState.Error("Ingrese su contraseña de acceso.")
            return
        }

        if (cleanClave.length < 4) {
            _authState.value = AuthState.Error("La contraseña debe tener al menos 4 caracteres.")
            return
        }

        viewModelScope.launch {
            _authState.value = AuthState.Loading

            val isOfflineSimulated = userPreferences.offlineSimulationFlow.first()
            val response = if (!isOfflineSimulated) {
                withContext(Dispatchers.IO) {
                    try {
                        authApiService.login(LoginRequest(rut = cleanRut, clave = cleanClave))
                    } catch (_: Exception) {
                        null
                    }
                }
            } else {
                null
            }

            if (response != null && response.isSuccessful && response.body() != null) {
                val authBody = response.body()!!
                tokenManager?.saveTokens(
                    accessToken = authBody.accessToken,
                    refreshToken = authBody.refreshToken,
                    expiresInSeconds = authBody.expiresIn
                )

                val payload = tokenManager?.decodeJwtPayload(authBody.accessToken)
                val rol = parseRole(authBody.usuario?.rol ?: payload?.rol)
                val nombre = authBody.usuario?.nombre ?: payload?.nombre ?: "Colaborador TEQMED"
                val email = authBody.usuario?.email ?: "${cleanRut.filter { it.isLetterOrDigit() }.lowercase()}@teqmed.cl"
                val formattedRut = authBody.usuario?.rut ?: cleanRut

                // Sincronizar caché segura en Room para futuros inicios de sesión sin cobertura
                repository?.guardarOSincronizarUsuarioLocal(
                    rut = formattedRut,
                    nombre = nombre,
                    email = email,
                    clave = cleanClave,
                    rol = rol,
                    isSyncedWithBackend = true,
                    allowOverwriteExisting = true
                )

                val session = UserSession(nombre = nombre, rut = formattedRut, rol = rol)
                userPreferences.saveUserSession(session.nombre, session.rut, session.rol)
                userPreferences.saveRememberPreference(rememberMe, formattedRut)
                repository?.dispararSincronizacionAutomatica()
                _authState.value = AuthState.Success(session)
            } else if (response != null && response.code() == 401) {
                // Si el usuario fue registrado previamente en modo offline en este dispositivo,
                // verificar su hash local y sincronizar su cuenta con la API REST automáticamente.
                val localCheck = repository?.autenticarUsuarioLocal(cleanRut, cleanClave)
                val localUser = localCheck?.getOrNull()
                if (localUser != null && !localUser.isSyncedWithBackend) {
                    syncPendingLocalUserAndCompleteLogin(localUser.rut, localUser.nombre, localUser.email, cleanClave, localUser.rol, rememberMe)
                } else {
                    val serverError = parseErrorBody(response.errorBody()?.string())
                        ?: "Credenciales incorrectas. Verifique su RUT y contraseña."
                    _authState.value = AuthState.Error(serverError)
                }
            } else {
                // Modo sin conexión al servidor: validar estrictamente contra usuarios registrados en Room
                authenticateOfflineStrictly(cleanRut, cleanClave, rememberMe)
            }
        }
    }

    /**
     * Registro de nuevos usuarios con persistencia en API REST (`/api/v1/auth/register`) y Room SQLite.
     */
    fun registerUser(
        nombre: String,
        rut: String,
        email: String,
        clave: String,
        confirmarClave: String,
        rol: UserRole,
        rememberMe: Boolean = true
    ) {
        val cleanNombre = nombre.trim()
        val formattedRut = RutValidator.formatRut(rut.trim())
        val cleanEmail = email.trim().lowercase()
        val cleanClave = clave.trim()
        val cleanConfirm = confirmarClave.trim()

        if (cleanNombre.length < 3) {
            _authState.value = AuthState.Error("Ingrese su nombre y apellido (mínimo 3 caracteres).")
            return
        }

        if (!RutValidator.isValid(formattedRut)) {
            _authState.value = AuthState.Error("El RUT ingresado no es válido (Módulo 11).")
            return
        }

        if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            _authState.value = AuthState.Error("Ingrese un correo electrónico corporativo válido.")
            return
        }

        if (cleanClave.length < 4) {
            _authState.value = AuthState.Error("La contraseña debe tener al menos 4 caracteres.")
            return
        }

        if (cleanClave != cleanConfirm) {
            _authState.value = AuthState.Error("Las contraseñas no coinciden.")
            return
        }

        viewModelScope.launch {
            _authState.value = AuthState.Loading

            val isOfflineSimulated = userPreferences.offlineSimulationFlow.first()
            val remoteRes = if (!isOfflineSimulated) {
                withContext(Dispatchers.IO) {
                    try {
                        authApiService.register(
                            RegisterRequest(
                                rut = formattedRut,
                                nombre = cleanNombre,
                                email = cleanEmail,
                                clave = cleanClave,
                                rol = rol.name
                            )
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
            } else {
                null
            }

            if (remoteRes != null && remoteRes.isSuccessful && remoteRes.body() != null) {
                val body = remoteRes.body()!!
                tokenManager?.saveTokens(body.accessToken, body.refreshToken, body.expiresIn)

                repository?.guardarOSincronizarUsuarioLocal(
                    rut = formattedRut,
                    nombre = cleanNombre,
                    email = cleanEmail,
                    clave = cleanClave,
                    rol = rol,
                    isSyncedWithBackend = true,
                    allowOverwriteExisting = true
                )

                val session = UserSession(nombre = cleanNombre, rut = formattedRut, rol = rol)
                userPreferences.saveUserSession(session.nombre, session.rut, session.rol)
                userPreferences.saveRememberPreference(rememberMe, formattedRut)
                repository?.dispararSincronizacionAutomatica()
                _authState.value = AuthState.Success(session)
            } else if (remoteRes != null && (remoteRes.code() == 409 || remoteRes.code() == 400)) {
                val errMsg = parseErrorBody(remoteRes.errorBody()?.string())
                    ?: "Ya existe una cuenta registrada con este RUT o correo."
                _authState.value = AuthState.Error(errMsg)
            } else {
                // Registro offline en Room SQLite (se sincronizará con la API al iniciar sesión con red)
                val localResult = repository?.guardarOSincronizarUsuarioLocal(
                    rut = formattedRut,
                    nombre = cleanNombre,
                    email = cleanEmail,
                    clave = cleanClave,
                    rol = rol,
                    isSyncedWithBackend = false,
                    allowOverwriteExisting = false
                )

                if (localResult != null && localResult.isFailure) {
                    _authState.value = AuthState.Error(
                        localResult.exceptionOrNull()?.message ?: "No fue posible registrar el usuario."
                    )
                    return@launch
                }

                tokenManager?.let { tm ->
                    val (access, refresh) = tm.generateDemoJwt(formattedRut, cleanNombre, rol.name, 28800)
                    tm.saveTokens(access, refresh, 28800)
                }

                val session = UserSession(nombre = cleanNombre, rut = formattedRut, rol = rol)
                userPreferences.saveUserSession(session.nombre, session.rut, session.rol)
                userPreferences.saveRememberPreference(rememberMe, formattedRut)
                repository?.dispararSincronizacionAutomatica()
                _authState.value = AuthState.Success(session)
            }
        }
    }

    private suspend fun syncPendingLocalUserAndCompleteLogin(
        rut: String,
        nombre: String,
        email: String,
        clave: String,
        rol: UserRole,
        rememberMe: Boolean
    ) {
        val regRes = withContext(Dispatchers.IO) {
            try {
                authApiService.register(RegisterRequest(rut, nombre, email, clave, rol.name))
            } catch (_: Exception) {
                null
            }
        }
        if (regRes != null && regRes.isSuccessful && regRes.body() != null) {
            val body = regRes.body()!!
            tokenManager?.saveTokens(body.accessToken, body.refreshToken, body.expiresIn)
            repository?.guardarOSincronizarUsuarioLocal(rut, nombre, email, clave, rol, true, true)
        } else {
            tokenManager?.let { tm ->
                val (access, refresh) = tm.generateDemoJwt(rut, nombre, rol.name, 28800)
                tm.saveTokens(access, refresh, 28800)
            }
        }
        val session = UserSession(nombre = nombre, rut = rut, rol = rol)
        userPreferences.saveUserSession(nombre, rut, rol)
        userPreferences.saveRememberPreference(rememberMe, rut)
        repository?.dispararSincronizacionAutomatica()
        _authState.value = AuthState.Success(session)
    }

    private suspend fun authenticateOfflineStrictly(rut: String, clave: String, rememberMe: Boolean) {
        if (repository != null) {
            val localAuth = repository.autenticarUsuarioLocal(rut, clave)
            if (localAuth.isFailure) {
                _authState.value = AuthState.Error(
                    localAuth.exceptionOrNull()?.message ?: "Credenciales inválidas en modo local."
                )
                return
            }
            val user = localAuth.getOrThrow()
            tokenManager?.let { tm ->
                val (access, refresh) = tm.generateDemoJwt(user.rut, user.nombre, user.rol.name, 28800)
                tm.saveTokens(access, refresh, 28800)
            }
            val session = UserSession(nombre = user.nombre, rut = user.rut, rol = user.rol)
            userPreferences.saveUserSession(user.nombre, user.rut, user.rol)
            userPreferences.saveRememberPreference(rememberMe, user.rut)
            _authState.value = AuthState.Success(session)
        } else {
            val matchedAccount = DemoAccountsCatalog.findByRut(rut)
            if (matchedAccount == null || matchedAccount.claveDemo != clave) {
                _authState.value = AuthState.Error("Usuario no encontrado o contraseña incorrecta.")
                return
            }
            tokenManager?.let { tm ->
                val (access, refresh) = tm.generateDemoJwt(matchedAccount.rut, matchedAccount.nombre, matchedAccount.role.name, 28800)
                tm.saveTokens(access, refresh, 28800)
            }
            val session = UserSession(nombre = matchedAccount.nombre, rut = matchedAccount.rut, rol = matchedAccount.role)
            userPreferences.saveUserSession(session.nombre, session.rut, session.rol)
            userPreferences.saveRememberPreference(rememberMe, matchedAccount.rut)
            _authState.value = AuthState.Success(session)
        }
    }

    /**
     * Autenticación con Biometría (Huella Digital / BiometricPrompt)
     */
    fun loginWithBiometrics(context: Context, onSuccess: () -> Unit) {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            _authState.value = AuthState.Error("No se pudo inicializar el servicio de biometría en esta vista.")
            return
        }
        loginWithBiometrics(activity, onSuccess)
    }

    fun loginWithBiometrics(activity: FragmentActivity, onSuccess: () -> Unit) {
        if (!BiometricAuthManager.canAuthenticate(activity)) {
            _authState.value = AuthState.Error("El dispositivo no tiene biometría configurada o activa.")
            return
        }

        BiometricAuthManager.showPrompt(
            activity = activity,
            title = "Autenticación Biométrica",
            subtitle = "Ingreso como ${userSession.value.nombre} (${userSession.value.rol.displayName})",
            onSuccess = {
                viewModelScope.launch {
                    val current = userSession.value
                    tokenManager?.let { tm ->
                        if (tm.isTokenExpired()) {
                            val (access, refresh) = tm.generateDemoJwt(
                                rut = current.rut,
                                nombre = current.nombre,
                                rol = current.rol.name,
                                expiresInSeconds = 28800
                            )
                            tm.saveTokens(access, refresh, 28800)
                        }
                    }
                    _authState.value = AuthState.Success(current)
                    repository?.dispararSincronizacionAutomatica()
                    onSuccess()
                }
            },
            onError = { errorMsg ->
                _authState.value = AuthState.Error(errorMsg)
            }
        )
    }

    /**
     * Selector rápido de roles para pruebas en terreno y demostración.
     */
    fun switchRole(newRole: UserRole) {
        viewModelScope.launch {
            val account = DemoAccountsCatalog.forRole(newRole)
            userPreferences.saveUserSession(account.nombre, account.rut, newRole)
            authenticateDemoAccountOnlineOrFallback(account.rut, account.nombre, account.claveDemo, newRole)
            repository?.dispararSincronizacionAutomatica()
        }
    }

    /**
     * Conmuta activamente la cuenta de prueba en tiempo de ejecución, actualiza tokens JWT
     * y emite estado de éxito para navegación inmediata con 1 toque.
     */
    fun switchAccountAndLogin(newRole: UserRole, onComplete: ((UserRole) -> Unit)? = null) {
        viewModelScope.launch {
            val account = DemoAccountsCatalog.forRole(newRole)
            userPreferences.saveUserSession(account.nombre, account.rut, newRole)
            authenticateDemoAccountOnlineOrFallback(account.rut, account.nombre, account.claveDemo, newRole)
            repository?.dispararSincronizacionAutomatica()

            val newSession = UserSession(nombre = account.nombre, rut = account.rut, rol = newRole)
            _authState.value = AuthState.Success(newSession)
            onComplete?.invoke(newRole)
        }
    }

    private suspend fun authenticateDemoAccountOnlineOrFallback(
        rut: String,
        nombre: String,
        clave: String,
        role: UserRole
    ) {
        val remoteTokensSaved = withContext(Dispatchers.IO) {
            try {
                val res = authApiService.login(LoginRequest(rut = rut, clave = clave))
                if (res.isSuccessful && res.body() != null) {
                    val body = res.body()!!
                    tokenManager?.saveTokens(body.accessToken, body.refreshToken, body.expiresIn)
                    true
                } else {
                    false
                }
            } catch (_: Exception) {
                false
            }
        }

        if (!remoteTokensSaved) {
            tokenManager?.let { tm ->
                val (access, refresh) = tm.generateDemoJwt(rut, nombre, role.name, 28800)
                tm.saveTokens(access, refresh, 28800)
            }
        }
    }

    /**
     * Cierre de sesión seguro: revoca tokens JWT en servidor y almacenamiento local,
     * reinicia el estado de autenticación y ejecuta el callback de redirección hacia Login.
     */
    fun logout(onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            val currentRefresh = tokenManager?.getRefreshToken()
            if (!currentRefresh.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    try {
                        authApiService.logout(LogoutRequest(currentRefresh))
                    } catch (_: Exception) {
                        // Best-effort en modo offline
                    }
                }
            }
            tokenManager?.clearTokens()
            _authState.value = AuthState.Idle
            onComplete?.invoke()
        }
    }

    private fun parseErrorBody(rawBody: String?): String? {
        if (rawBody.isNullOrBlank()) return null
        return try {
            JSONObject(rawBody).optString("error").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseRole(roleString: String?): UserRole {
        if (roleString == null) return UserRole.TECNICO
        return try {
            UserRole.valueOf(roleString.uppercase())
        } catch (_: Exception) {
            when {
                roleString.contains("SUPERVISOR", ignoreCase = true) -> UserRole.SUPERVISOR
                roleString.contains("FINANZAS", ignoreCase = true) -> UserRole.FINANZAS
                else -> UserRole.TECNICO
            }
        }
    }

    private fun Context.findFragmentActivity(): FragmentActivity? {
        var currentContext = this
        while (currentContext is ContextWrapper) {
            if (currentContext is FragmentActivity) return currentContext
            currentContext = currentContext.baseContext
        }
        return null
    }

    class Factory(
        private val userPreferences: UserPreferences,
        private val tokenManager: TokenManager? = null,
        private val repository: TeqGastosRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(userPreferences, tokenManager, repository) as T
        }
    }
}
