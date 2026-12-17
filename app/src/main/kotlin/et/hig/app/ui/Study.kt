package et.hig.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import et.hig.app.data.LoadedLaw
import et.hig.core.ArticleRef
import et.hig.core.Folder

/** The open Articles, like the tabs of a browser. */
@Composable
fun TabStrip(
    tabs: List<ArticleRef>,
    laws: List<LoadedLaw>,
    current: ArticleRef?,
    onOpen: (ArticleRef) -> Unit,
    onClose: (ArticleRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEach { tab ->
            val law = laws.find { it.info.id == tab.lawId } ?: return@forEach
            val name = law.info.shortTitle.removePrefix("Revised ").removeSuffix(" Code")
            InputChip(
                selected = tab == current,
                onClick = { onOpen(tab) },
                label = { Text("$name ${tab.article}") },
                trailingIcon = {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close tab",
                        modifier = Modifier.size(InputChipDefaults.IconSize).clickable { onClose(tab) },
                    )
                },
            )
        }
    }
}

@Composable
fun FolderDialog(
    folders: List<Folder>,
    ref: ArticleRef,
    onToggle: (String) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Article ${ref.article} to a folder") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                folders.forEach { folder ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onToggle(folder.name) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = ref in folder.refs, onCheckedChange = { onToggle(folder.name) })
                        Text(folder.name)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("New folder") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            onCreate(name)
                            name = ""
                        },
                        enabled = name.isNotBlank() && folders.none { it.name == name.trim() },
                    ) { Text("Add") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

/** Both directions of the references between Articles. */
@Composable
fun LinkedSheet(
    law: LoadedLaw,
    mentions: List<Int>,
    mentionedBy: List<Int>,
    onOpen: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
            listOf("This Article mentions" to mentions, "Mentioned by" to mentionedBy).forEach { (title, numbers) ->
                if (numbers.isNotEmpty()) {
                    SectionLabel(title, Modifier.padding(horizontal = 20.dp))
                    numbers.forEach { number ->
                        Text(
                            law.law.article(number)!!.heading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(number) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                    }
                }
            }
            Text(
                "Found automatically from the words \"Article …\", so the list may be incomplete.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
}
