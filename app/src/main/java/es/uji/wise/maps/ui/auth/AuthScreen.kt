package es.uji.wise.maps.ui.auth

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.R
import es.uji.wise.maps.ui.components.*

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import es.uji.wise.maps.BuildConfig
import es.uji.wise.maps.ui.SaveSummary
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
            val register = uiState.mode == AuthMode.REGISTER
            Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.wise_logo), "Wise", Modifier.size(64.dp))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Wise", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Tag("v${BuildConfig.VERSION_NAME}", color = colors.secondaryContainer, ink = colors.secondary)
                }
                Text("Tu gestor inteligente de rutas, vehículos y lugares de interés.",
                    Modifier.padding(top = 6.dp, start = 16.dp, end = 16.dp),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center)
            }
            Segments(listOf("Iniciar sesión" to R.drawable.ic_login, "Crear cuenta" to R.drawable.ic_person_add),
                uiState.mode.ordinal) { onSelectMode(AuthMode.entries[it]) }
            uiState.banner?.let { StatusBannerCard(it, onDismissBanner) }
            WiseCard(Modifier.padding(top = 8.dp), padding = 20.dp, spacing = 16.dp) {
                if (register) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Nombre completo", style = MaterialTheme.typography.labelMedium)
                        WiseInput(uiState.nombre, onNombreChange, "Carlos Mendoza Ríos", icon = R.drawable.ic_badge)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Correo electrónico", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        if (register && uiState.email.isNotBlank()) {
                            Text(if (uiState.isEmailValid) "Formato válido" else "Correo incompleto",
                                color = if (uiState.isEmailValid) colors.primary else colors.error,
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    WiseInput(uiState.email, onEmailChange, "ejemplo@wise.com", icon = R.drawable.ic_alternate_email,
                        keyboard = KeyboardType.Email, error = register && uiState.email.isNotBlank() && !uiState.isEmailValid) {
                        if (register && uiState.isEmailValid) {
                            Symbol(R.drawable.ic_check_circle, color = colors.primary)
                            Spacer(Modifier.width(10.dp))
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Contraseña", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        if (!register) {
                            Text("¿Olvidaste tu contraseña?", Modifier.clickable(onClick = onRequestPasswordRecovery),
                                style = MaterialTheme.typography.labelSmall, color = colors.primary)
                        }
                    }
                    WiseInput(uiState.password, onPasswordChange, if (register) "Mínimo 8 caracteres" else "••••••••••••",
                        icon = R.drawable.ic_lock, keyboard = KeyboardType.Password,
                        transformation = if (uiState.passwordVisible) VisualTransformation.None else PasswordVisualTransformation()) {
                        ActionIcon(if (uiState.passwordVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                            if (uiState.passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                            onClick = onTogglePasswordVisibility)
                    }
                }
                if (register) {
                    PasswordStrength(uiState.passwordStrengthScore)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(uiState.acceptsTerms, onTermsAcceptanceChange)
                        Text("Acepto las Condiciones de Servicio y la política de privacidad.",
                            Modifier.clickable(onClick = onShowTermsInfo).padding(vertical = 6.dp),
                            style = MaterialTheme.typography.bodySmall, color = colors.primary)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(true, onCheckedChange = null, enabled = false,
                            colors = CheckboxDefaults.colors(disabledCheckedColor = colors.primary))
                        Text("Recordar sesión", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant)
                        GpsStatus()
                    }
                }
                Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small) {
                    Text(if (register) "Crear cuenta en Wise" else "Iniciar sesión")
                    Spacer(Modifier.width(12.dp))
                    Symbol(if (register) R.drawable.ic_person_add else R.drawable.ic_arrow_forward)
                }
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
        2 -> colors.tertiary
        else -> colors.primary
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
                Image(painterResource(R.drawable.wise_avatar), null, Modifier.size(52.dp).clip(CircleShape))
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
                Symbol(R.drawable.ic_logout, color = colors.primary)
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
            Symbol(if (lastSave == null) R.drawable.ic_info else R.drawable.ic_check, color = colors.primary)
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
