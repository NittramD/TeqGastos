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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.teqgastos.data.security.BiometricAuthManager
import com.example.teqgastos.model.DemoAccount
import com.example.teqgastos.model.DemoAccountsCatalog
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.ui.components.GlassmorphicBackground
import com.example.teqgastos.ui.components.GlassmorphicButton
import com.example.teqgastos.ui.components.GlassmorphicCard
import com.example.teqgastos.ui.components.NeumorphicButton
import com.example.teqgastos.ui.components.NeumorphicCard
import com.example.teqgastos.ui.components.NielsenHelpDialog
import com.example.teqgastos.ui.components.RutValidator
import com.example.teqgastos.ui.components.TeqGastosBrandLogo
import com.example.teqgastos.ui.theme.NeuPressed
import com.example.teqgastos.ui.theme.NeuSurface
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.viewmodel.AuthState
import com.example.teqgastos.ui.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    onLoginSuccess: (UserRole) -> Unit
) {
    val session by authViewModel.userSession.collectAsState()
    val authState by authViewModel.authState.collectAsState()
    val savedRememberUser by authViewModel.rememberUser.collectAsState()
    val savedRememberedRut by authViewModel.rememberedRut.collectAsState()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var showHelpDialog by remember { mutableStateOf(false) }

    // 0 = Iniciar Sesión, 1 = Crear Cuenta (Registro de Usuario)
    var authTabIndex by rememberSaveable { mutableIntStateOf(0) }

    // Estado del formulario Iniciar Sesión
    var rutInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var rememberMe by rememberSaveable { mutableStateOf(true) }
    var initializedFromPrefs by rememberSaveable { mutableStateOf(false) }

    // Estado del formulario Crear Cuenta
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
                rutInput = savedRememberedRut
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

    GlassmorphicBackground {
        Scaffold(
            containerColor = Color.Transparent
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // 1. Cabecera Corporativa TEQMED SpA
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = { showHelpDialog = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = "Guía y Usabilidad (Leyes de Nielsen)",
                                tint = TeqPrimary
                            )
                        }
                    }

                    TeqGastosBrandLogo(
                        size = 88.dp,
                        animated = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "TEQMED SpA",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = TeqPrimary
                    )
                    Text(
                        text = "TeqGastos – Portal de Colaboradores",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Mantenimiento y Equipamiento Médico · Macrozona Sur",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )

                    Spacer(modifier = Modifier.height(18.dp))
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

                // 3. Tarjeta Principal Neumórfica: Iniciar Sesión / Crear Cuenta
                item {
                    val isLoading = authState is AuthState.Loading
                    val textFieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TeqPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        focusedContainerColor = NeuSurface,
                        unfocusedContainerColor = NeuSurface
                    )

                    NeumorphicCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        elevation = 5.dp
                    ) {
                        // Selector Segmentado: Iniciar Sesión vs Crear Cuenta
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(NeuPressed)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AuthModeTabButton(
                                title = "Iniciar Sesión",
                                icon = Icons.Default.LockOpen,
                                selected = authTabIndex == 0,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    authViewModel.resetAuthState()
                                    authTabIndex = 0
                                }
                            )
                            AuthModeTabButton(
                                title = "Crear Cuenta",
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
                            // --- FORMULARIO INICIAR SESIÓN ---
                            Text(
                                text = "Acceso de Usuarios",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TeqPrimary
                            )
                            Text(
                                text = "Ingrese con su RUT y contraseña registrada en TEQMED:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = rutInput,
                                onValueChange = { input ->
                                    rutInput = RutValidator.formatRut(input)
                                    if (authState is AuthState.Error) authViewModel.resetAuthState()
                                },
                                label = { Text("RUT Usuario") },
                                placeholder = { Text("Ej: 17.482.913-K") },
                                leadingIcon = {
                                    Icon(Icons.Default.Badge, contentDescription = null, tint = TeqPrimary)
                                },
                                trailingIcon = {
                                    if (rutInput.isNotEmpty()) {
                                        if (isLoginRutValid) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "RUT Válido",
                                                tint = Color(0xFF2E7D32)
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
                                            text = "Dígito verificador inválido (Módulo 11)",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else if (isLoginRutValid) {
                                        Text(text = "RUT chileno verificado", color = Color(0xFF2E7D32))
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
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = TeqPrimary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (passwordVisible) "Ocultar clave" else "Mostrar clave",
                                            tint = TeqPrimary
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
                                    colors = CheckboxDefaults.colors(checkedColor = TeqPrimary)
                                )
                                Text(
                                    text = "Recordar mi RUT en este dispositivo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            GlassmorphicButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    authViewModel.loginWithCredentials(rutInput, passwordInput, rememberMe)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                cornerRadius = 16.dp,
                                elevation = 6.dp
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Verificando credenciales...",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.LockOpen,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Iniciar Sesión",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            if (isBiometricAvailable) {
                                Spacer(modifier = Modifier.height(12.dp))
                                NeumorphicButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        authViewModel.loginWithBiometrics(context, onSuccess = {})
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    cornerRadius = 14.dp,
                                    elevation = 3.dp,
                                    backgroundColor = NeuSurface
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = "Huella Digital",
                                        tint = TeqPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Ingreso Biométrico (${session.nombre})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TeqPrimary
                                    )
                                }
                            }
                        } else {
                            // --- FORMULARIO CREAR CUENTA (REGISTRO DE USUARIOS) ---
                            Text(
                                text = "Registro de Nuevo Usuario",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TeqPrimary
                            )
                            Text(
                                text = "Cree su cuenta personal sincronizada con la API REST y SQLite:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = regNombre,
                                onValueChange = {
                                    regNombre = it
                                    if (authState is AuthState.Error) authViewModel.resetAuthState()
                                },
                                label = { Text("Nombre y Apellido") },
                                placeholder = { Text("Ej: Camila Rojas") },
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = TeqPrimary)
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
                                onValueChange = { input ->
                                    regRut = RutValidator.formatRut(input)
                                    if (authState is AuthState.Error) authViewModel.resetAuthState()
                                },
                                label = { Text("RUT Chileno") },
                                placeholder = { Text("Ej: 18.312.509-5") },
                                leadingIcon = {
                                    Icon(Icons.Default.Badge, contentDescription = null, tint = TeqPrimary)
                                },
                                trailingIcon = {
                                    if (regRut.isNotEmpty()) {
                                        if (isRegRutValid) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "RUT Válido",
                                                tint = Color(0xFF2E7D32)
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
                                            text = "Dígito verificador inválido (Módulo 11)",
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
                                    Icon(Icons.Default.Email, contentDescription = null, tint = TeqPrimary)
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
                                text = "Rol Asignado en TEQMED:",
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
                                            selectedContainerColor = TeqPrimary,
                                            selectedLabelColor = Color.White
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
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = TeqPrimary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { regPasswordVisible = !regPasswordVisible }) {
                                        Icon(
                                            imageVector = if (regPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            tint = TeqPrimary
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
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = TeqPrimary)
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

                            GlassmorphicButton(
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
                                    .height(54.dp),
                                cornerRadius = 16.dp,
                                elevation = 6.dp
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Registrando cuenta...",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Registrar e Ingresar",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }

                // 4. Accesos Rápidos para Probar Roles (DemoAccountsCatalog)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = TeqPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Accesos Rápidos · Probar Roles",
                                style = MaterialTheme.typography.labelMedium,
                                color = TeqPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Toque una tarjeta para autocompletar sus credenciales en el login, o pulse \"Entrar\" para ingresar directo al rol:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Start
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                DemoAccountsCatalog.ALL_ACCOUNTS.forEach { account ->
                    item(key = account.role.name) {
                        val roleIcon = when (account.role) {
                            UserRole.TECNICO -> Icons.Default.Build
                            UserRole.SUPERVISOR -> Icons.Default.SupervisorAccount
                            UserRole.FINANZAS -> Icons.Default.AccountBalance
                        }
                        NeuRoleSelectionCard(
                            account = account,
                            icon = roleIcon,
                            isSelected = session.rol == account.role,
                            onSelect = {
                                authViewModel.resetAuthState()
                                authViewModel.switchRole(account.role)
                                authTabIndex = 0
                                rutInput = account.rut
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
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) TeqPrimary else Color.Transparent,
        shadowElevation = if (selected) 3.dp else 0.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun NeuRoleSelectionCard(
    account: DemoAccount,
    icon: ImageVector,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onQuickEnter: () -> Unit
) {
    GlassmorphicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        elevation = if (isSelected) 7.dp else 3.dp,
        backgroundColor = if (isSelected) Color(0xEBFFFFFF) else Color(0xC8FFFFFF),
        onClick = onSelect
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isSelected) TeqPrimary else TeqPrimary.copy(alpha = 0.12f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) Color.White else TeqPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.role.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${account.nombre} · ${account.rut}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TeqPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Autocompletar (${account.claveDemo})" + (account.patenteVehiculo?.let { " · Móvil $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF00838F),
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = account.resumenPermisos,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) TeqPrimary else TeqPrimary.copy(alpha = 0.12f),
                onClick = onQuickEnter
            ) {
                Text(
                    text = "Entrar",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) Color.White else TeqPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}
