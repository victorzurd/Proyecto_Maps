package es.uji.wise.maps.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import es.uji.wise.maps.R

@Composable
fun Symbol(@DrawableRes id: Int, size: Dp = 20.dp, color: Color = LocalContentColor.current, label: String? = null) {
    Icon(painterResource(id), label, Modifier.size(size), tint = color)
}

@Composable
internal fun ProfileIcon(size: Dp, label: String? = null) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).background(colors.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Symbol(R.drawable.ic_person_fill, size * 0.6f, colors.onPrimaryContainer, label)
    }
}

@Composable
fun ActionIcon(@DrawableRes icon: Int, label: String, color: Color = MaterialTheme.colorScheme.secondary,
               onClick: () -> Unit) {
    IconButton(onClick = onClick) { Symbol(icon, color = color, label = label) }
}

@Composable
fun FavoriteAction(favorite: Boolean, name: String, onClick: () -> Unit) {
    ActionIcon(
        if (favorite) R.drawable.ic_star_fill else R.drawable.ic_star,
        if (favorite) "Quitar $name de favoritos" else "Añadir $name a favoritos",
        if (favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
        onClick
    )
}

@Composable
fun WiseCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    spacing: Dp = 12.dp,
    color: Color = MaterialTheme.colorScheme.surface,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, shadowElevation = 1.dp,
        color = color, contentColor = MaterialTheme.colorScheme.onSurface, border = border) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        action()
    }
}

@Composable
fun Tag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    ink: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    icon: Int? = null
) {
    Row(modifier.clip(CircleShape).background(color).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Symbol(icon, 14.dp, ink)
        Text(text, style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun IconTile(icon: Int, size: Dp = 48.dp, active: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(size).background(if (active) colors.primaryContainer else colors.surfaceContainerHigh,
        RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Symbol(icon, size / 2, if (active) colors.primary else colors.secondary)
    }
}

@Composable
fun WiseButton(
    text: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = if (secondary) ButtonDefaults.buttonColors(colors.surfaceContainer, colors.onSurface)
            else ButtonDefaults.buttonColors(),
        elevation = if (secondary) null else ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
    ) {
        Symbol(icon)
        Spacer(Modifier.width(10.dp))
        Text(text, textAlign = TextAlign.Center)
    }
}

@Composable
fun Segments(
    options: List<Pair<String, Int>>,
    selected: Int,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = if (solid) MaterialTheme.shapes.small else CircleShape
    Row(modifier.fillMaxWidth().clip(shape).background(if (solid) colors.surfaceContainerLow else colors.surfaceContainerHigh)
        .selectableGroup().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEachIndexed { index, (text, icon) ->
            val active = index == selected
            val ink = when {
                !active -> colors.secondary
                solid -> colors.onPrimary
                else -> colors.primary
            }
            Surface(Modifier.weight(1f).clip(shape).selectable(active, role = Role.Tab) { onSelect(index) },
                shape = shape, color = when {
                    !active -> Color.Transparent
                    solid -> colors.primary
                    else -> colors.surface
                }, shadowElevation = if (active) 1.dp else 0.dp) {
                Row(Modifier.heightIn(min = 40.dp).padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    Symbol(icon, 18.dp, ink)
                    Text(text, style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun WiseInput(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    transformation: VisualTransformation = VisualTransformation.None,
    rounded: Boolean = false,
    error: Boolean = false,
    onSearch: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val shape = if (rounded) CircleShape else MaterialTheme.shapes.small
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val border = when {
        error -> colors.error
        focused -> colors.primary
        else -> Color.Transparent
    }
    BasicTextField(
        value, onChange,
        modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = placeholder }
            .clip(shape).background(if (rounded) colors.surface else colors.surfaceContainerLow)
            .border(1.5.dp, border, shape),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard,
            imeAction = if (onSearch != null) ImeAction.Search else ImeAction.Done),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSearch?.invoke() },
            onDone = { focus.clearFocus() }),
        visualTransformation = transformation,
        decorationBox = { input ->
            Row(Modifier.heightIn(min = 48.dp).padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Symbol(icon, color = if (rounded) colors.primary else colors.secondary)
                    Spacer(Modifier.width(10.dp))
                }
                Box(Modifier.weight(1f).padding(vertical = 10.dp, horizontal = 2.dp)) {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.secondary)
                    input()
                }
                trailing()
            }
        }
    )
}

@Composable
fun InfoPanel(text: String, title: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLow, MaterialTheme.shapes.small)
        .padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Symbol(R.drawable.ic_info, 18.dp, colors.primary)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.labelMedium)
            Text(text, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
fun DeleteDialog(title: String, detail: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onCancel, icon = { Symbol(R.drawable.ic_delete, 28.dp, colors.error) },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(detail) },
        confirmButton = {
            Button(onConfirm, colors = ButtonDefaults.buttonColors(colors.error, colors.onError)) { Text("Eliminar") }
        },
        dismissButton = { TextButton(onCancel) { Text("Cancelar") } }
    )
}

@Composable
fun GpsStatus() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var active by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        val manager = context.getSystemService(android.location.LocationManager::class.java)
        active = manager?.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) == true
        onPauseOrDispose { }
    }
    val colors = MaterialTheme.colorScheme
    Tag(if (active) "● GPS activo" else "GPS inactivo",
        color = if (active) colors.primaryContainer else colors.surfaceContainer,
        ink = if (active) colors.onPrimaryContainer else colors.secondary)
}

@Composable
fun FilterPill(label: String, active: Boolean, icon: Int? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (active) colors.onPrimary else colors.onSurface
    Row(Modifier.heightIn(min = 40.dp).clip(CircleShape).selectable(active, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.background(if (active) colors.primary else colors.surfaceContainer, CircleShape)
            .padding(horizontal = 13.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (icon != null) Symbol(icon, 15.dp, if (!active && icon == R.drawable.ic_star_fill) colors.tertiary else ink)
            Text(label, style = MaterialTheme.typography.labelMedium, color = ink)
        }
    }
}
