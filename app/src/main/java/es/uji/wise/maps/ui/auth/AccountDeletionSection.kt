package es.uji.wise.maps.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.ui.theme.WiseIcons

@Composable
internal fun AccountDeletionSection(email: String, deleting: Boolean, onDecision: (Boolean) -> Unit) {
    var showConfirmation by rememberSaveable(email) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.3f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Eliminación de cuenta", style = MaterialTheme.typography.titleMedium)
            Text(
                "Se borrarán de forma permanente tus lugares, vehículos, rutas guardadas y preferencias.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            OutlinedButton(
                onClick = { showConfirmation = true },
                enabled = !deleting,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.error),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)
            ) {
                Text("Eliminar cuenta")
            }
        }
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = {},
            icon = { CircularProgressIndicator(Modifier.size(28.dp)) },
            title = { Text("Eliminando cuenta…") },
            confirmButton = {}
        )
    } else if (showConfirmation) {
        fun decide(confirmed: Boolean) {
            showConfirmation = false
            onDecision(confirmed)
        }
        AlertDialog(
            onDismissRequest = { decide(false) },
            icon = { Icon(WiseIcons.Info, contentDescription = null, tint = colors.error) },
            title = { Text("¿Eliminar tu cuenta?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(email, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    Text("Perderás todos tus datos y se cerrará tu sesión. Esta acción no se puede deshacer.")
                }
            },
            confirmButton = {
                Button(
                    onClick = { decide(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)
                ) { Text("Eliminar cuenta") }
            },
            dismissButton = {
                TextButton(onClick = { decide(false) }) { Text("Cancelar", color = colors.onSurface) }
            }
        )
    }
}
