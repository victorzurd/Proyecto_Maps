package es.uji.wise.maps.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.R

enum class BannerKind {
    INFO,
    SUCCESS,
    ERROR
}

data class StatusBanner(
    val message: String,
    val kind: BannerKind
)

@Composable
fun StatusBannerCard(
    banner: StatusBanner,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val (containerColor, contentColor, icon) = when (banner.kind) {
        BannerKind.INFO -> Triple(colors.surfaceContainerHigh, colors.onSurface, R.drawable.ic_info)
        BannerKind.SUCCESS -> Triple(colors.primaryContainer, colors.onPrimaryContainer, R.drawable.ic_check_circle)
        BannerKind.ERROR -> Triple(colors.errorContainer, colors.onErrorContainer, R.drawable.ic_info)
    }

    val tint = if (banner.kind == BannerKind.INFO) colors.primary else contentColor

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Symbol(icon, color = tint)
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Symbol(R.drawable.ic_close, 16.dp, contentColor, "Cerrar aviso")
            }
        }
    }
}
