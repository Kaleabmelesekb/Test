package et.hig.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import et.hig.app.AppViewModel
import et.hig.app.data.LoadedLaw
import et.hig.app.data.Settings
import et.hig.app.data.ThemeChoice

/** Appearance controls, shared by Settings and the reader's bottom sheet. */
@Composable
fun TextSettings(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel("Theme")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeChoice.entries.forEach { choice ->
                FilterChip(
                    selected = settings.theme == choice,
                    onClick = { onChange { it.copy(theme = choice) } },
                    label = { Text(choice.label) },
                    modifier = Modifier.testTag("theme-${choice.name}"),
                )
            }
        }
        SectionLabel("Text size · ${settings.textSize.toInt()}")
        Slider(
            value = settings.textSize,
            onValueChange = { size -> onChange { it.copy(textSize = size) } },
            valueRange = 13f..28f,
            steps = 14,
        )
        SectionLabel("Line spacing")
        Slider(
            value = settings.lineSpacing,
            onValueChange = { spacing -> onChange { it.copy(lineSpacing = spacing) } },
            valueRange = 1.2f..2f,
        )
        SwitchRow("Serif font", null, settings.serif) { on -> onChange { it.copy(serif = on) } }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = detail?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

@Composable
fun SettingsScreen(sample: LoadedLaw, settings: Settings, viewModel: AppViewModel, onAbout: () -> Unit) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            TextSettings(settings, viewModel::updateSettings)

            // Real text from the law, so the preview is never made-up wording.
            sample.law.article(1)?.let { article ->
                Text(
                    article.paragraphs.first(),
                    style = settings.readingStyle(),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                )
                Text("${article.heading} · preview", style = MaterialTheme.typography.labelSmall)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            SwitchRow("Keep screen on while reading", null, settings.keepScreenOn) { on ->
                viewModel.updateSettings { it.copy(keepScreenOn = on) }
            }
            SwitchRow(
                "Link cross-references",
                "Tap “Article 5” in a text to preview it",
                settings.linkReferences,
            ) { on -> viewModel.updateSettings { it.copy(linkReferences = on) } }

            ListItem(
                headlineContent = { Text("Reset reading progress") },
                modifier = Modifier.clickable { confirmReset = true },
            )
            ListItem(
                headlineContent = { Text("About, sources and accuracy") },
                modifier = Modifier.clickable(onClick = onAbout),
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset reading progress?") },
            text = { Text("Your bookmarks, highlights and notes are kept.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetProgress()
                        confirmReset = false
                    },
                ) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}
