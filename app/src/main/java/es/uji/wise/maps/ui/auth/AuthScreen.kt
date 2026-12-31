package es.uji.wise.maps.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.ui.SaveSummary
import es.uji.wise.maps.ui.components.StatusBannerCard
import es.uji.wise.maps.ui.theme.WiseIcons
import es.uji.wise.maps.ui.theme.WisePlum
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AuthScreen(
    uiState: AuthUiState,
    onSelectMode: (AuthMode) -> Unit,
    onNombreChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    lastSave: SaveSummary?,
    onTermsAcceptanceChange: (Boolean) -> Unit,
    onRequestPasswordRecovery: () -> Unit,
    onSubmit: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: (Boolean) -> Unit,
    onGoToMap: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    onShowTermsInfo: () -> Unit = {},
    preferencesContent: @Composable (String) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    LaunchedEffect(uiState.banner) {
        if (uiState.banner != null) scroll.scrollTo(0)
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val session = uiState.activeSession
        if (session != null && session.autenticado) {
            uiState.banner?.let { StatusBannerCard(banner = it, onDismiss = onDismissBanner) }
            ActiveSessionCard(
                userName = uiState.activeUserName,
                email = session.email,
                lastSave = lastSave,
                onGoToMap = onGoToMap,
                onLogout = onLogout
            )
            preferencesContent(session.email)
            AccountDeletionSection(
                email = session.email,
                deleting = uiState.deletingAccount,
                onDecision = onDeleteAccount
            )
        } else {
            Row(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(WisePlum),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "W",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                Text(
                    "Wise Maps",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.surfaceVariant)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuthModeTab(
                    "Iniciar Sesión",
                    WiseIcons.Login,
                    uiState.mode == AuthMode.LOGIN,
                    Modifier.weight(1f)
                ) { onSelectMode(AuthMode.LOGIN) }
                AuthModeTab(
                    "Crear Cuenta",
                    WiseIcons.PersonAdd,
                    uiState.mode == AuthMode.REGISTER,
                    Modifier.weight(1f)
                ) { onSelectMode(AuthMode.REGISTER) }
            }

            uiState.banner?.let { StatusBannerCard(banner = it, onDismiss = onDismissBanner) }

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = colors.surface),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (uiState.mode == AuthMode.REGISTER) {
                        AuthField(
                            value = uiState.nombre,
                            onValueChange = onNombreChange,
                            label = "Nombre Completo",
                            placeholder = "Carlos Mendoza Ríos",
                            leading = WiseIcons.Badge,
                            keyboardType = KeyboardType.Text
                        )
                    }

                    val emailValid = uiState.isEmailValid
                    val emailStatusColor = when {
                        emailValid -> colors.tertiary
                        uiState.email.isBlank() -> colors.onSurfaceVariant
                        else -> colors.error
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Correo Electrónico",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (uiState.mode == AuthMode.REGISTER) {
                                val emailLabel = when {
                                    uiState.email.isBlank() -> "Formato requerido"
                                    emailValid -> "Formato válido"
                                    else -> "Correo incompleto"
                                }
                                Text(emailLabel, style = MaterialTheme.typography.labelSmall, color = emailStatusColor)
                            }
                        }
                        AuthInput(
                            value = uiState.email,
                            onValueChange = onEmailChange,
                            placeholder = if (uiState.mode == AuthMode.REGISTER) "conductor@wise.com" else "ejemplo@wise.com",
                            leading = WiseIcons.Email,
                            trailing = if (uiState.mode == AuthMode.REGISTER) {
                                when {
                                    uiState.email.isBlank() -> WiseIcons.Email
                                    emailValid -> WiseIcons.Check
                                    else -> WiseIcons.Close
                                }
                            } else null,
                            trailingTint = emailStatusColor,
                            keyboardType = KeyboardType.Email
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Contraseña",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (uiState.mode == AuthMode.LOGIN) {
                                Text(
                                    "¿Olvidaste tu contraseña?",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    modifier = Modifier
                                        .heightIn(min = 32.dp)
                                        .clickable(role = Role.Button, onClick = onRequestPasswordRecovery)
                                        .padding(vertical = 6.dp)
                                )
                            }
                        }
                        AuthInput(
                            value = uiState.password,
                            onValueChange = onPasswordChange,
                            placeholder = if (uiState.mode == AuthMode.REGISTER) "Mínimo 8 caracteres" else "••••••••••••",
                            leading = WiseIcons.Lock,
                            trailing = WiseIcons.Visibility,
                            trailingContentDescription = if (uiState.passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                            onTrailingClick = onTogglePasswordVisibility,
                            keyboardType = KeyboardType.Password,
                            visualTransformation = if (uiState.passwordVisible) VisualTransformation.None else PasswordVisualTransformation()
                        )
                    }

                    if (uiState.mode == AuthMode.REGISTER) {
                        PasswordStrength(score = uiState.passwordStrengthScore)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AuthCheckbox(checked = uiState.acceptsTerms, onCheckedChange = onTermsAcceptanceChange)
                            Text(
                                buildAnnotatedString {
                                    append("Acepto las ")
                                    withStyle(
                                        SpanStyle(
                                            color = colors.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = TextDecoration.Underline
                                        )
                                    ) { append("Condiciones de Servicio") }
                                    append(" y la política de privacidad y gestión de flota.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(role = Role.Button, onClick = onShowTermsInfo)
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(WiseIcons.Lock, null, Modifier.size(18.dp), tint = colors.primary)
                            Text(
                                "La sesión seguirá abierta en este dispositivo hasta que la cierres en Cuenta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (uiState.mode == AuthMode.LOGIN) "Iniciar sesión" else "Crear Cuenta en Wise",
                                fontWeight = FontWeight.SemiBold
                            )
                            if (uiState.mode == AuthMode.LOGIN) {
                                Text("→", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(WiseIcons.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (selected) colors.surface else Color.Transparent,
            contentColor = if (selected) colors.primary else colors.onSurfaceVariant
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leading: ImageVector,
    keyboardType: KeyboardType
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        AuthInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            leading = leading,
            keyboardType = keyboardType
        )
    }
}

@Composable
private fun AuthInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leading: ImageVector,
    keyboardType: KeyboardType,
    trailing: ImageVector? = null,
    trailingTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingContentDescription: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .padding(start = 14.dp, end = if (onTrailingClick != null) 0.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(leading, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    innerTextField()
                }
                if (trailing != null) {
                    Spacer(Modifier.width(4.dp))
                    val trailingModifier = if (onTrailingClick != null) {
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onTrailingClick)
                    } else {
                        Modifier
                    }
                    Box(modifier = trailingModifier, contentAlignment = Alignment.Center) {
                        Icon(
                            trailing,
                            contentDescription = trailingContentDescription,
                            tint = trailingTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun AuthCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Checkbox),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (checked) colors.primary else colors.surface)
                .border(1.dp, if (checked) colors.primary else colors.outline, RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    WiseIcons.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun PasswordStrength(score: Int) {
    val colors = MaterialTheme.colorScheme
    val safeScore = score.coerceIn(0, 4)
    val labels = listOf("Sin ingresar", "Débil", "Media", "Buena", "Excelente")
    val color = when (safeScore) {
        0, 1 -> colors.error
        2 -> colors.secondary
        else -> colors.tertiary
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Robustez de clave", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(
                labels[safeScore],
                style = MaterialTheme.typography.labelSmall,
                color = if (safeScore == 0) colors.onSurfaceVariant else color
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(4) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (safeScore > index) color else colors.outline.copy(alpha = 0.45f))
                )
            }
        }
    }
}

@Composable
private fun ActiveSessionCard(
    userName: String?,
    email: String,
    lastSave: SaveSummary?,
    onGoToMap: () -> Unit,
    onLogout: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colors.surface)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(WiseIcons.Account, contentDescription = null, tint = colors.primary)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(userName ?: "Usuario Wise Maps", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                    Text(email, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            LocalSavePanel(lastSave)
            Button(
                onClick = onGoToMap,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                )
            ) {
                Text("Explorar mapa y guardar lugares")
            }
            TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                Icon(WiseIcons.Logout, contentDescription = null, tint = colors.primary)
                Spacer(Modifier.width(8.dp))
                Text("Cerrar sesión", color = colors.primary)
            }
        }
    }
}

@Composable
private fun LocalSavePanel(lastSave: SaveSummary?) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                if (lastSave == null) WiseIcons.Info else WiseIcons.Check,
                null,
                Modifier.size(20.dp),
                tint = colors.tertiary
            )
            Text("Guardado automático", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
        }
        if (lastSave == null) {
            Text(
                "Al salir, Wise Maps guardará tus datos y preferencias en este dispositivo.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface
            )
        } else {
            val date = Instant.ofEpochMilli(lastSave.timestamp).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.forLanguageTag("es-ES")))
            Text("Última copia local · $date", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((label, count) in listOf(
                    "Lugares" to lastSave.places,
                    "Vehículos" to lastSave.vehicles,
                    "Rutas" to lastSave.routes
                )) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            count.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    }
                }
            }
            Text(
                "Tus datos y preferencias están disponibles sin conexión.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
