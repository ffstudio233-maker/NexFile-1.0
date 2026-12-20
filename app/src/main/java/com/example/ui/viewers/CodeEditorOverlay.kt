package com.example.ui.viewers

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.PillTag
import com.example.ui.theme.AccentCode
import com.example.ui.theme.AccentWarning
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoFontFamily
import com.example.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun CodeEditorOverlay(
    path: String,
    title: String,
    onMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val palette = LocalGlassPalette.current
    val file = remember(path) { File(path) }

    var editorValue by remember { mutableStateOf(TextFieldValue("")) }
    var originalText by remember { mutableStateOf("") }
    var encoding by remember { mutableStateOf("UTF-8") }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val isDirty = editorValue.text != originalText

    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(FileUtils.detectMimeType(file.name))
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(editorValue.text.toByteArray(Charsets.UTF_8))
                }
                onMessage("Saved copy via Storage Access Framework")
            }.onFailure { onMessage("Save As failed: ${it.localizedMessage}") }
        }
    }

    LaunchedEffect(path) {
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = file.readBytes()
                val limited = if (bytes.size > 512 * 1024) bytes.copyOf(512 * 1024) else bytes
                encoding = FileUtils.detectEncoding(limited)
                val decoded = String(limited, Charsets.UTF_8)
                originalText = decoded
                editorValue = TextFieldValue(decoded)
            }.onFailure {
                onMessage("Could not open text file: ${it.localizedMessage}")
            }
        }
    }

    fun tryClose() {
        if (isDirty) showDiscardDialog = true else onClose()
    }

    BackHandler { tryClose() }

    val syntaxColor = palette.accent
    val keywordColor = palette.accentTertiary
    val commentColor = palette.textSecondary
    val stringColor = Color(0xFFFBBF24)
    val matchHighlightBg = palette.accent.copy(alpha = 0.35f)

    val transformation = remember(searchQuery, palette) {
        VisualTransformation { raw ->
            val annotated = highlightCode(
                text = raw.text,
                extension = file.extension.lowercase(),
                searchQuery = searchQuery,
                keywordColor = keywordColor,
                stringColor = stringColor,
                commentColor = commentColor,
                accentColor = syntaxColor,
                matchBg = matchHighlightBg
            )
            TransformedText(annotated, OffsetMapping.Identity)
        }
    }

    val matchCount = remember(editorValue.text, searchQuery) {
        if (searchQuery.isBlank()) 0
        else editorValue.text.lowercase().windowed(searchQuery.length).count { it == searchQuery.lowercase() }
    }

    GlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Toolbar
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                cornerRadius = 20.dp,
                strong = true
            ) {
                Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { tryClose() }, modifier = Modifier.testTag("code_editor_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                PillTag(label = encoding, tint = AccentCode)
                                if (isDirty) PillTag(label = "Unsaved", tint = AccentWarning)
                            }
                        }
                        IconButton(onClick = { showSearch = !showSearch }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search in file", tint = palette.textPrimary)
                        }
                        IconButton(onClick = {
                            runCatching {
                                file.writeText(editorValue.text, Charsets.UTF_8)
                                originalText = editorValue.text
                                onMessage("Saved \"${file.name}\"")
                            }.onFailure { onMessage("Save failed: ${it.localizedMessage}") }
                        }, modifier = Modifier.testTag("code_editor_save")) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save file", tint = if (isDirty) palette.accent else palette.textSecondary)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = {
                            editorValue = editorValue.copy(selection = TextRange(0, editorValue.text.length))
                        }) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all", tint = palette.textSecondary)
                        }
                        IconButton(onClick = {
                            val selected = if (editorValue.selection.collapsed) editorValue.text
                            else editorValue.text.substring(editorValue.selection.min, editorValue.selection.max)
                            clipboard.setText(AnnotatedString(selected))
                            onMessage("Copied to clipboard")
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = palette.textSecondary)
                        }
                        IconButton(onClick = { saveAsLauncher.launch(file.name) }) {
                            Icon(Icons.Rounded.SaveAs, contentDescription = "Save As", tint = palette.textSecondary)
                        }
                    }

                    if (showSearch) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Find in file…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("$matchCount", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        }
                    }
                }
            }

            // Code canvas with line number gutter
            val lines = remember(editorValue.text) { editorValue.text.split('\n').size.coerceAtLeast(1) }
            val vScroll = rememberScrollState()
            val hScroll = rememberScrollState()

            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                cornerRadius = 18.dp,
                strong = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(vScroll)
                        .padding(vertical = 12.dp)
                ) {
                    // Line numbers gutter
                    Column(
                        modifier = Modifier
                            .background(palette.bgStart.copy(alpha = 0.45f))
                            .padding(horizontal = 10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        for (n in 1..lines) {
                            Text(
                                text = n.toString(),
                                style = TextStyle(
                                    fontFamily = MonoFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = palette.textSecondary.copy(alpha = 0.65f)
                                )
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(hScroll)
                            .padding(end = 16.dp)
                    ) {
                        BasicTextField(
                            value = editorValue,
                            onValueChange = { editorValue = it },
                            visualTransformation = transformation,
                            cursorBrush = SolidColor(palette.accent),
                            textStyle = TextStyle(
                                fontFamily = MonoFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = palette.textPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Unsaved changes") },
            text = { Text("You have unsaved edits in \"${file.name}\". Save before closing?") },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { file.writeText(editorValue.text, Charsets.UTF_8) }
                    showDiscardDialog = false
                    onClose()
                }) { Text("Save & Close") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onClose()
                }) { Text("Discard") }
            }
        )
    }
}

private fun highlightCode(
    text: String,
    extension: String,
    searchQuery: String,
    keywordColor: Color,
    stringColor: Color,
    commentColor: Color,
    accentColor: Color,
    matchBg: Color
): AnnotatedString = buildAnnotatedString {
    append(text)
    val keywords = when (extension) {
        "kt", "kts", "java" -> listOf(
            "package", "import", "class", "data", "object", "fun", "val", "var",
            "return", "if", "else", "when", "for", "while", "private", "public",
            "override", "suspend", "true", "false", "null", "void", "new", "final"
        )
        "py" -> listOf("def", "class", "import", "from", "return", "if", "elif", "else", "for", "while", "True", "False", "None")
        "js", "ts" -> listOf("const", "let", "var", "function", "return", "if", "else", "for", "while", "class", "import", "export", "true", "false", "null")
        else -> emptyList()
    }

    // Keywords
    if (keywords.isNotEmpty()) {
        val kwRegex = Regex("\\b(${keywords.joinToString("|")})\\b")
        kwRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
    }

    // Strings
    Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'").findAll(text).forEach { m ->
        addStyle(SpanStyle(color = stringColor), m.range.first, m.range.last + 1)
    }

    // Tags for HTML/XML
    if (extension == "xml" || extension == "html" || extension == "htm") {
        Regex("</?[a-zA-Z0-9_:-]+|/>|>").findAll(text).forEach { m ->
            addStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
    }

    // Comments
    Regex("//[^\\n]*|#[^\\n]*").findAll(text).forEach { m ->
        addStyle(SpanStyle(color = commentColor), m.range.first, m.range.last + 1)
    }

    // Search match highlight
    if (searchQuery.isNotBlank()) {
        val lowerText = text.lowercase()
        val lowerQ = searchQuery.lowercase()
        var start = 0
        while (start < lowerText.length) {
            val found = lowerText.indexOf(lowerQ, start)
            if (found < 0) break
            addStyle(SpanStyle(background = matchBg, fontWeight = FontWeight.Bold), found, found + lowerQ.length)
            start = found + lowerQ.length
        }
    }
}
