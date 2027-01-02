package es.uji.wise.maps.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.uji.wise.maps.ui.theme.WiseIcons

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
        BannerKind.INFO -> Triple(colors.surfaceContainerHigh, colors.onSurface, WiseIcons.Info)
        BannerKind.SUCCESS -> Triple(colors.primaryContainer, colors.onPrimaryContainer, WiseIcons.Check)
        BannerKind.ERROR -> Triple(colors.errorContainer, colors.onErrorContainer, WiseIcons.Info)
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
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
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
                Icon(
                    imageVector = WiseIcons.Close,
                    contentDescription = "Cerrar aviso",
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
