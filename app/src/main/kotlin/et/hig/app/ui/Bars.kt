package et.hig.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import et.hig.app.data.Settings
import et.hig.app.data.ThemeChoice

/** What the top bars can do, the same on every screen. */
class Actions(
    val search: () -> Unit,
    val saved: () -> Unit,
    val about: () -> Unit,
    val settings: Settings,
    val update: ((Settings) -> Settings) -> Unit,
)

@Composable
fun GreenBar(
    title: @Composable () -> Unit,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    TopAppBar(
        title = title,
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = BarGreen,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}

/** The "aA" button and the sheet it opens. */
@Composable
fun TextButtonAction(actions: Actions) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(Icons.Filled.FormatSize, contentDescription = "Text appearance") }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            ) {
                Text("Text size")
                Slider(
                    value = actions.settings.textSize,
                    onValueChange = { size -> actions.update { it.copy(textSize = size) } },
                    valueRange = 13f..28f,
                    steps = 14,
                )
                Text("Line spacing")
                Slider(
                    value = actions.settings.lineSpacing,
                    onValueChange = { value -> actions.update { it.copy(lineSpacing = value) } },
                    valueRange = 1.2f..2f,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = actions.settings.theme == choice,
                            onClick = { actions.update { it.copy(theme = choice) } },
                            label = { Text(choice.label) },
                            modifier = Modifier.testTag("theme-${choice.name}"),
                        )
                    }
                }
                Toggle("Serif font", actions.settings.serif) { on -> actions.update { it.copy(serif = on) } }
                Toggle("Keep screen on", actions.settings.keepScreenOn) { on ->
                    actions.update { it.copy(keepScreenOn = on) }
                }
                Toggle("Link Article numbers", actions.settings.linkReferences) { on ->
                    actions.update { it.copy(linkReferences = on) }
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
