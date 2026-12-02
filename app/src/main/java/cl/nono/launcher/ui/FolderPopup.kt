package cl.nono.launcher.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import cl.nono.launcher.FolderBackground
import cl.nono.launcher.FolderLook
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cl.nono.launcher.data.AppInfo
import cl.nono.launcher.data.DragSource
import cl.nono.launcher.data.Folder
import cl.nono.launcher.ui.drag.DragController
import cl.nono.launcher.ui.drag.DraggableItem

/**
 * Carpeta abierta: nombre editable (tócalo para cambiarlo) y sus apps.
 * Arrastra una app hacia afuera para sacarla.
 */
@Composable
fun FolderPopup(
    folder: Folder,
    appsByKey: Map<String, AppInfo>,
    drag: DragController,
    dragSource: DragSource,
    style: IconStyle,
    onLaunch: (AppInfo) -> Unit,
    appMenu: (AppInfo) -> List<MenuAction>,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
    onDragStarted: () -> Unit,
    modifier: Modifier = Modifier,
    editableName: Boolean = true,
    look: FolderLook = FolderLook(),
) {
    val colors = MaterialTheme.colorScheme
    val cols = look.columns.coerceIn(3, 6)
    val (panel, onPanel) = when (look.background) {
        FolderBackground.THEME -> colors.surfaceContainer to colors.onSurface
        FolderBackground.LIGHT -> Color(0xFFF4F4F4) to Color(0xFF1B1B1B)
        FolderBackground.DARK -> Color(0xFF1E1E1E) to Color.White
        FolderBackground.GLASS -> Color.White.copy(alpha = 0.18f) to Color.White
    }
    val focus = LocalFocusManager.current
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    val nameFocus = remember { FocusRequester() }
    val apps = folder.apps.mapNotNull { appsByKey[it] }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(look.radius.dp))
                .background(panel)
                .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } } // no cerrar al tocar dentro
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Nombre editable con un lápiz chico al lado
            if (look.showName) Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                val titleStyle = MaterialTheme.typography.titleLarge
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                val density = androidx.compose.ui.platform.LocalDensity.current
                val nameWidth = with(density) {
                    measurer.measure(name.ifEmpty { "Carpeta" }, titleStyle).size.width.toDp() + 8.dp
                }
                BasicTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onRename(it.ifBlank { "Carpeta" })
                    },
                    singleLine = true,
                    readOnly = !editableName,
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        color = onPanel,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier
                        .width(nameWidth.coerceIn(40.dp, 260.dp))
                        .focusRequester(nameFocus),
                )
                if (editableName) Spacer(Modifier.width(6.dp))
                if (editableName) Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Cambiar nombre",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { nameFocus.requestFocus() },
                )
            }
            if (look.showName) Spacer(Modifier.height(12.dp))
            val appStyle = style.copy(onWallpaper = look.background == FolderBackground.GLASS || look.background == FolderBackground.DARK)

            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            apps.chunked(cols).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { app ->
                        DraggableItem(
                            key = app.key,
                            source = dragSource,
                            controller = drag,
                            menu = appMenu(app),
                            onTap = { onLaunch(app) },
                            onDragStarted = onDragStarted,
                            modifier = Modifier.weight(1f),
                        ) {
                            AppVisual(app, appStyle)
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            }
        }
    }
}
