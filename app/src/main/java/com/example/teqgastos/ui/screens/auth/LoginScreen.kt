package com.example.teqgastos.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.teqgastos.data.security.BiometricAuthManager
import com.example.teqgastos.model.DemoAccount
import com.example.teqgastos.model.DemoAccountsCatalog
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.ui.components.NielsenHelpDialog
import com.example.teqgastos.ui.components.RutValidator
import com.example.teqgastos.ui.components.rutEditable
import com.example.teqgastos.ui.components.RutVisualTransformation
import com.example.teqgastos.ui.components.TeqButton
import com.example.teqgastos.ui.components.TeqCard
import com.example.teqgastos.ui.components.TeqGastosBrandLogo
import com.example.teqgastos.ui.theme.TeqLime
import com.example.teqgastos.ui.theme.TeqPaper
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.viewmodel.AuthState
import com.example.teqgastos.ui.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    onLoginSuccess: (UserRole) -> Unit
) {
    val authState by authViewModel.authState.collectAsState()
    val savedRememberUser by authViewModel.rememberUser.collectAsState()
    val savedRememberedRut by authViewModel.rememberedRut.collectAsState()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val isLoading = authState is AuthState.Loading
    var showHelpDialog by remember { mutableStateOf(false) }

    // 0 = Iniciar sesión, 1 = Crear cuenta (Registro de Usuario)
    var authTabIndex by rememberSaveable { mutableIntStateOf(0) }

    // Estado del formulario Iniciar sesión
    var rutInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var rememberMe by rememberSaveable { mutableStateOf(true) }
    var initializedFromPrefs by rememberSaveable { mutableStateOf(false) }

    // Estado del formulario Crear cuenta
    var regNombre by rememberSaveable { mutableStateOf("") }
    var regRut by rememberSaveable { mutableStateOf("") }
    var regEmail by rememberSaveable { mutableStateOf("") }
    var regRoleName by rememberSaveable { mutableStateOf(UserRole.TECNICO.name) }
    var regPassword by rememberSaveable { mutableStateOf("") }
    var regConfirmPassword by rememberSaveable { mutableStateOf("") }
    var regPasswordVisible by rememberSaveable { mutableStateOf(false) }

    val regSelectedRole = remember(regRoleName) {
        try {
            UserRole.valueOf(regRoleName)
        } catch (_: Exception) {
            UserRole.TECNICO
        }
    }

    LaunchedEffect(savedRememberUser, savedRememberedRut) {
        if (!initializedFromPrefs) {
            rememberMe = savedRememberUser
            if (savedRememberUser && savedRememberedRut.isNotBlank() && rutInput.isBlank()) {
                rutInput = savedRememberedRut.rutEditable()
            }
            initializedFromPrefs = true
        }
    }

    val isLoginRutValid = remember(rutInput) { RutValidator.isValid(rutInput) }
    val isRegRutValid = remember(regRut) { RutValidator.isValid(regRut) }

    val isBiometricAvailable = remember(context) {
        BiometricAuthManager.canAuthenticate(context)
    }

    // Monitoreo reactivo de autenticación para navegación fluida según rol
    LaunchedEffect(authState) {
        if (authState is AuthState.Success) {
            onLoginSuccess((authState as AuthState.Success).session.rol)
        }
    }

    if (showHelpDialog) {
        NielsenHelpDialog(onDismissRequest = { showHelpDialog = false })
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Scaffold(
            modifier = Modifier.widthIn(max = 600.dp),
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp)
                            .clip(RoundedCornerShape(24.dp)).background(TeqPrimary).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TeqGastosBrandLogo(size = 56.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("TeqGastos", style = MaterialTheme.typography.headlineMedium,
                                fontFamily = FontFamily.Serif, color = TeqPaper)
                            Text("TEQMED SpA", style = MaterialTheme.typography.labelMedium, color = TeqLime)
                        }
                        IconButton(onClick = { showHelpDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.HelpOutline, "Ayuda", tint = TeqPaper)
                        }
                    }
                }

                // 2. Banner de Feedback de Error Animado
                item {
                    AnimatedVisibility(
                        visible = authState is AuthState.Error,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        if (authState is AuthState.Error) {
                            val errorMessage = (authState as AuthState.Error).message
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.95f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { authViewModel.resetAuthState() }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cerrar error",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Tarjeta Principal Neumórfica: Iniciar sesión / Crear cuenta
                item {
                    val textFieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )

                    TeqCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                    ) {
                        // Selector Segmentado: Iniciar sesión vs Crear cuenta
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AuthModeTabButton(
                                title = "Iniciar sesión",
                                icon = Icons.Default.LockOpen,
                                selected = authTabIndex == 0,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    authViewModel.resetAuthState()
                                    authTabIndex = 0
                                }
                            )
                            AuthModeTabButton(
                                title = "Crear cuenta",
                                icon = Icons.Default.PersonAdd,
                                selected = authTabIndex == 1,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    authViewModel.resetAuthState()
                                    authTabIndex = 1
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (authTabIndex == 0) {
                            OutlinedTextField(
                                value = rutInput,
                                visualTransformation = RutVisualTransformation,
                                onValueChange = { input ->
                                    rutInput = input.rutEditable()
                                    if (authState is AuthState.Error) authViewModel.resetAuthState()
                                },
                                label = { Text("RUT") },
                                placeholder = { Text("Ej: 17.482.913-K") },
                                leadingIcon = {
                                    Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                trailingIcon = {
                                    if (rutInput.isNotEmpty()) {
                                        if (isLoginRutValid) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "RUT Válido",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        } else if (rutInput.length >= 8) {
                                            Icon(
                                                imageVector = Icons.Default.ErrorOutline,
                                                contentDescription = "RUT Inválido",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                },
                                isError = rutInput.length >= 8 && !isLoginRutValid,
                                supportingText = {
                                    if (rutInput.length >= 8 && !isLoginRutValid) {
                                        Text(
                                            text = "Revisa el dígito verificador del RUT",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else if (isLoginRutValid) {
                                        Text(text = "RUT válido", color = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = {
                                    passwordInput = it
                                    if (authState is AuthState.Error) authViewModel.resetAuthState()
                                },
                                label = { Text("Contraseña") },
                                placeholder = { Text("Ingrese su contraseña") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (passwordVisible) "Ocultar clave" else "Mostrar clave",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (isLoading) return@KeyboardActions
                                        focusManager.clearFocus()
                                        authViewModel.loginWithCredentials(rutInput, passwordInput, rememberMe)
                                    }
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { rememberMe = !rememberMe }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = rememberMe,
                                    onCheckedChange = { rememberMe = it },
                                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = "Recordar mi RUT",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            TeqButton(
                                enabled = !isLoading,
                                onClick = {
                                    focusManager.clearFocus()
                                    authViewModel.loginWithCredentials(rutInput, passwordInput, rememberMe)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = LocalContentColor.current,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Verificando…",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalContentColor.current
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.LockOpen,
                                        contentDescription = null,
                                        tint = LocalContentColor.current,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Iniciar sesión",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalContentColor.current
                                    )
                                }
                            }

                            if (isBiometricAvailable) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        authViewModel.loginWithBiometrics(context, onSuccess = {})
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    enabled = !isLoading
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = "Huella Digital",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Usar biometría",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = regNombre,
                                onValueChange = {
                                    regNombre = it
                                    if (authState is AuthState.Error) authViewModel.resetAuthState()
                                },
                                label = { Text("Nombre y Apellido") },
                                placeholder = { Text("Ej: Camila Rojas") },
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = regRut,
                                visualTransformation = RutVisualTransformation,
                                onValueChange = { input ->
                                    regRut = input.rutEditable()
                                    if (authState is AuthState.Error) authViewModel.resetAuthState()
                                },
                                label = { Text("RUT") },
                                placeholder = { Text("Ej: 18.312.509-5") },
                                leadingIcon = {
                                    Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                trailingIcon = {
                                    if (regRut.isNotEmpty()) {
                                        if (isRegRutValid) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "RUT Válido",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        } else if (regRut.length >= 8) {
                                            Icon(
                                                imageVector = Icons.Default.ErrorOutline,
                                                contentDescription = "RUT Inválido",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                },
                                isError = regRut.length >= 8 && !isRegRutValid,
                                supportingText = {
                                    if (regRut.length >= 8 && !isRegRutValid) {
                                        Text(
                                            text = "Revisa el dígito verificador del RUT",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            OutlinedTextField(
                                value = regEmail,
                                onValueChange = {
                                    regEmail = it
                                    if (authState is AuthState.Error) authViewModel.resetAuthState()
                                },
                                label = { Text("Correo Corporativo") },
                                placeholder = { Text("usuario@teqmed.cl") },
                                leadingIcon = {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Rol en TEQMED",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(
                                    UserRole.TECNICO to "Técnico",
                                    UserRole.SUPERVISOR to "Supervisor",
                                    UserRole.FINANZAS to "Finanzas"
                                ).forEach { (roleOption, shortLabel) ->
                                    val selected = regSelectedRole == roleOption
                                    FilterChip(
                                        selected = selected,
                                        onClick = { regRoleName = roleOption.name },
                                        label = {
                                            Text(
                                                text = shortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = regPassword,
                                onValueChange = { regPassword = it },
                                label = { Text("Crear Contraseña") },
                                placeholder = { Text("Mínimo 4 caracteres") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { regPasswordVisible = !regPasswordVisible }) {
                                        Icon(
                                            imageVector = if (regPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                visualTransformation = if (regPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            val passwordsMismatch = regConfirmPassword.isNotEmpty() && regPassword != regConfirmPassword
                            OutlinedTextField(
                                value = regConfirmPassword,
                                onValueChange = { regConfirmPassword = it },
                                label = { Text("Confirmar Contraseña") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                isError = passwordsMismatch,
                                supportingText = {
                                    if (passwordsMismatch) {
                                        Text(
                                            text = "Las contraseñas no coinciden",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                },
                                visualTransformation = if (regPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (isLoading) return@KeyboardActions
                                        focusManager.clearFocus()
                                        authViewModel.registerUser(
                                            nombre = regNombre,
                                            rut = regRut,
                                            email = regEmail,
                                            clave = regPassword,
                                            confirmarClave = regConfirmPassword,
                                            rol = regSelectedRole,
                                            rememberMe = rememberMe
                                        )
                                    }
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            TeqButton(
                                enabled = !isLoading,
                                onClick = {
                                    focusManager.clearFocus()
                                    authViewModel.registerUser(
                                        nombre = regNombre,
                                        rut = regRut,
                                        email = regEmail,
                                        clave = regPassword,
                                        confirmarClave = regConfirmPassword,
                                        rol = regSelectedRole,
                                        rememberMe = rememberMe
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = LocalContentColor.current,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Registrando cuenta...",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalContentColor.current
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = null,
                                        tint = LocalContentColor.current,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Crear cuenta e ingresar",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalContentColor.current
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }

                item {
                    Text("Accesos de prueba", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth())
                    Text("Toca un perfil para completar los datos o elige Entrar.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp))
                }

                DemoAccountsCatalog.ALL_ACCOUNTS.forEach { account ->
                    item(key = account.role.name) {
                        val roleIcon = when (account.role) {
                            UserRole.TECNICO -> Icons.Default.Build
                            UserRole.SUPERVISOR -> Icons.Default.SupervisorAccount
                            UserRole.FINANZAS -> Icons.Default.AccountBalance
                        }
                        RoleSelectionCard(
                            account = account,
                            icon = roleIcon,
                            isSelected = rutInput.equals(account.rut.rutEditable(), ignoreCase = true) && authTabIndex == 0,
                            enabled = !isLoading,
                            onSelect = {
                                authViewModel.resetAuthState()
                                authViewModel.switchRole(account.role)
                                authTabIndex = 0
                                rutInput = account.rut.rutEditable()
                                passwordInput = account.claveDemo
                            },
                            onQuickEnter = {
                                authViewModel.switchAccountAndLogin(account.role) { rol ->
                                    onLoginSuccess(rol)
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun AuthModeTabButton(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shadowElevation = 0.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RoleSelectionCard(
    account: DemoAccount,
    icon: ImageVector,
    isSelected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onQuickEnter: () -> Unit
) {
    TeqCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        backgroundColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
        onClick = onSelect.takeIf { enabled }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = account.role.displayName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                enabled = enabled,
                onClick = onQuickEnter
            ) {
                Text(
                    text = "Entrar",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                )
            }
        }
    }
}
