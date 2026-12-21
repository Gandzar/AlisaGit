package dev.bagja.alisagit.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.bagja.alisagit.util.EditorCommandEngine
import dev.bagja.alisagit.util.EditorSearchMatch
import kotlinx.coroutines.launch

/**
 * MT Manager-style Fullscreen Code Editor overlay with:
 * - Top toolbar (Back, Pin/Bookmark, Undo, Redo, Save, Pencil Line Actions, Overflow ⋮)
 * - 1-line expandable Find & Replace bar docked above symbol bar/keyboard
 * - Top-right match counter badge `(0)`, `(8)`, `(2/8)`
 * - Two-layer match highlight (dim green all matches, bright green + active line tint)
 * - Symbol bar above keyboard (`->`, `/`, `+`, `-`, `*`, `=`, `<`, `>`, `"`, `'`, `;`, `(`, `)`, `[`, `]`, `{`, `}`, `Tab`)
 */
@Composable
fun FullscreenCodeEditorOverlay(
    filePath: String,
    initialText: String,
    charsetLabel: String = "UTF-8",
    initialWordWrap: Boolean = true,
    initialReadOnly: Boolean = false,
    searchHistoryCsv: String = "",
    onRecordSearchHistory: (String) -> Unit = {},
    onWordWrapDefaultChanged: (Boolean) -> Unit = {},
    onSave: (String) -> Unit,
    onSaveAs: ((newPath: String, content: String) -> Unit)? = null,
    onReload: (() -> String?)? = null,
    onCloseWithUnsaved: ((currentText: String) -> Unit)? = null,
    onNotify: (String) -> Unit = {},
    onExitFullscreen: (latestText: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    var tfv by remember(filePath) {
        mutableStateOf(TextFieldValue(text = initialText, selection = TextRange(0)))
    }
    var lastSavedText by remember(filePath) { mutableStateOf(initialText) }
    val undoStack = remember(filePath) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(filePath) { mutableStateListOf<TextFieldValue>() }

    var wordWrap by remember(filePath) { mutableStateOf(initialWordWrap) }
    var readOnly by remember(filePath) { mutableStateOf(initialReadOnly) }
    var fontSizeSp by remember { mutableStateOf(13f) }
    var showLineNumbers by remember { mutableStateOf(true) }

    // Bookmarks (0-based line indices)
    val bookmarks = remember(filePath) { mutableStateListOf<Int>() }
    var showBookmarkMenu by remember { mutableStateOf(false) }

    // Menus & Dialogs
    var showPencilMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFileInfoDialog by remember { mutableStateOf(false) }
    var showStatsInsideInfo by remember { mutableStateOf(false) }
    var showGoToLineDialog by remember { mutableStateOf(false) }
    var showReplaceLineDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showPrefsDialog by remember { mutableStateOf(false) }
    var showFindMoreMenu by remember { mutableStateOf(false) }
    var showFindOptionsMenu by remember { mutableStateOf(false) }

    // Find & Replace State
    var findVisible by remember { mutableStateOf(true) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var replaceExpanded by remember { mutableStateOf(false) }
    var matchCase by remember { mutableStateOf(false) }
    var useRegex by remember { mutableStateOf(false) }
    var activeMatchIndex by remember { mutableStateOf(-1) }

    val searchHistory = remember(searchHistoryCsv) {
        searchHistoryCsv.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.take(10)
    }

    val matches: List<EditorSearchMatch> = remember(tfv.text, findQuery, matchCase, useRegex) {
        if (findQuery.isEmpty()) emptyList()
        else EditorCommandEngine.findMatches(tfv.text, findQuery, matchCase, useRegex)
    }

    LaunchedEffect(matches.size, findQuery) {
        activeMatchIndex = when {
            findQuery.isEmpty() || matches.isEmpty() -> -1
            activeMatchIndex in matches.indices -> activeMatchIndex
            else -> -1
        }
    }

    val matchBadgeText = remember(findQuery, matches.size, activeMatchIndex) {
        if (findQuery.isEmpty()) null
        else EditorCommandEngine.formatMatchCounter(matches.size, activeMatchIndex)
    }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    fun pushEdit(nextText: String, nextCursor: Int) {
        if (readOnly) {
            onNotify("Mode hanya baca aktif")
            return
        }
        undoStack.add(tfv)
        if (undoStack.size > 120) undoStack.removeAt(0)
        redoStack.clear()
        tfv = TextFieldValue(
            text = nextText,
            selection = TextRange(nextCursor.coerceIn(0, nextText.length))
        )
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun scrollToOffset(offset: Int) {
        val layout = textLayoutResult ?: return
        val safeOffset = offset.coerceIn(0, tfv.text.length)
        val line = layout.getLineForOffset(safeOffset)
        val y = layout.getLineTop(line).toInt().coerceAtLeast(0)
        scope.launch {
            verticalScroll.animateScrollTo((y - 120).coerceAtLeast(0))
        }
    }

    fun jumpToMatch(index: Int) {
        if (matches.isEmpty()) return
        val wrapped = ((index % matches.size) + matches.size) % matches.size
        activeMatchIndex = wrapped
        val m = matches[wrapped]
        tfv = tfv.copy(selection = TextRange(m.start, m.endExclusive))
        scrollToOffset(m.start)
        if (findQuery.isNotBlank()) onRecordSearchHistory(findQuery)
    }

    fun insertSymbol(symbol: String) {
        if (readOnly) {
            onNotify("Mode hanya baca aktif")
            return
        }
        val insert = if (symbol == "Tab") "    " else symbol
        val selStart = tfv.selection.min.coerceIn(0, tfv.text.length)
        val selEnd = tfv.selection.max.coerceIn(0, tfv.text.length)
        val next = tfv.text.substring(0, selStart) + insert + tfv.text.substring(selEnd)
        pushEdit(next, selStart + insert.length)
    }

    val currentLineIndex = remember(tfv.text, tfv.selection) {
        EditorCommandEngine.resolveLineBounds(tfv.text, tfv.selection.start).third
    }
    val hasUnsaved = tfv.text != lastSavedText
    val lineCount = remember(tfv.text) {
        if (tfv.text.isEmpty()) 1 else tfv.text.count { it == '\n' } + 1
    }

    // Back exits fullscreen cleanly without closing app
    BackHandler {
        onExitFullscreen(tfv.text)
    }

    val editorBg = Color(0xFF141916)
    val toolbarBg = Color(0xFF1C231F)
    val borderCol = Color(0xFF2E3B33)
    val dimMatchGreen = Color(0xFF2E7D32).copy(alpha = 0.32f)
    val activeMatchGreen = Color(0xFF00E676).copy(alpha = 0.48f)
    val activeLineTint = Color(0xFF4CAF50).copy(alpha = 0.14f)

    Dialog(
        onDismissRequest = { onExitFullscreen(tfv.text) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(editorBg)
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
                .testTag("fullscreen_code_editor_overlay")
        ) {
            // ===== TOP TOOLBAR =====
            Surface(
                color = toolbarBg,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onExitFullscreen(tfv.text) },
                            modifier = Modifier.testTag("fs_editor_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Keluar Mode Penuh",
                                tint = Color(0xFFE5EFE8)
                            )
                        }

                        // Title + match badge
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = filePath.substringAfterLast('/'),
                                    color = Color(0xFFE5EFE8),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (hasUnsaved) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .background(Color(0xFFFFB74D), RoundedCornerShape(50))
                                    )
                                }
                            }
                            Text(
                                text = "Brs ${currentLineIndex + 1}/$lineCount" +
                                    (if (readOnly) " • Baca Saja" else "") +
                                    (if (bookmarks.isNotEmpty()) " • ★${bookmarks.size}" else ""),
                                color = Color(0xFF9EB5A5),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Match counter badge (0) / (8) / (2/8) at top-right of header
                        if (matchBadgeText != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (matches.isEmpty()) Color(0xFF5D2A2A) else Color(0xFF1F4E2F),
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .testTag("fs_editor_match_badge")
                            ) {
                                Text(
                                    text = matchBadgeText,
                                    color = if (matches.isEmpty()) Color(0xFFFFB4AB) else Color(0xFF8FFFA8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Pin / Bookmark toggle
                        Box {
                            val isPinned = bookmarks.contains(currentLineIndex)
                            IconButton(
                                onClick = {
                                    if (isPinned) {
                                        bookmarks.remove(currentLineIndex)
                                        onNotify("Bookmark baris ${currentLineIndex + 1} dihapus")
                                    } else {
                                        bookmarks.add(currentLineIndex)
                                        bookmarks.sort()
                                        onNotify("Bookmark baris ${currentLineIndex + 1} disimpan")
                                    }
                                },
                                modifier = Modifier.testTag("fs_editor_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = "Pin / Bookmark posisi",
                                    tint = if (isPinned) Color(0xFFFFD54F) else Color(0xFFD0DDD3)
                                )
                            }
                            DropdownMenu(
                                expanded = showBookmarkMenu,
                                onDismissRequest = { showBookmarkMenu = false }
                            ) {
                                bookmarks.forEach { ln ->
                                    DropdownMenuItem(
                                        text = { Text("Baris ${ln + 1}") },
                                        leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                                        onClick = {
                                            showBookmarkMenu = false
                                            val off = EditorCommandEngine.lineStartForIndex(tfv.text, ln)
                                            tfv = tfv.copy(selection = TextRange(off))
                                            scrollToOffset(off)
                                        }
                                    )
                                }
                            }
                        }

                        // Undo
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty() && !readOnly) {
                                    redoStack.add(tfv)
                                    tfv = undoStack.removeAt(undoStack.lastIndex)
                                }
                            },
                            enabled = undoStack.isNotEmpty() && !readOnly,
                            modifier = Modifier.testTag("fs_editor_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo",
                                tint = if (undoStack.isNotEmpty() && !readOnly) Color(0xFFE5EFE8) else Color(0xFF5D6D63)
                            )
                        }

                        // Redo
                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty() && !readOnly) {
                                    undoStack.add(tfv)
                                    tfv = redoStack.removeAt(redoStack.lastIndex)
                                }
                            },
                            enabled = redoStack.isNotEmpty() && !readOnly,
                            modifier = Modifier.testTag("fs_editor_redo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Redo,
                                contentDescription = "Redo",
                                tint = if (redoStack.isNotEmpty() && !readOnly) Color(0xFFE5EFE8) else Color(0xFF5D6D63)
                            )
                        }

                        // Save
                        IconButton(
                            onClick = {
                                onSave(tfv.text)
                                lastSavedText = tfv.text
                                onNotify("Perubahan disimpan")
                            },
                            modifier = Modifier.testTag("fs_editor_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = "Simpan",
                                tint = if (hasUnsaved) Color(0xFF81C784) else Color(0xFFD0DDD3)
                            )
                        }

                        // Pencil Line Actions Menu
                        Box {
                            IconButton(
                                onClick = { showPencilMenu = true },
                                modifier = Modifier.testTag("fs_editor_pencil_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Aksi Baris",
                                    tint = Color(0xFFD0DDD3)
                                )
                            }
                            DropdownMenu(
                                expanded = showPencilMenu,
                                onDismissRequest = { showPencilMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Salin baris") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.copyCurrentLine(tfv.text, tfv.selection.start)
                                        res.copiedText?.let { copyToClipboard("baris", it) }
                                        onNotify("Baris disalin")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Potong baris") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCut, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.cutCurrentLine(tfv.text, tfv.selection.start)
                                        res.copiedText?.let { copyToClipboard("baris", it) }
                                        pushEdit(res.text, res.cursorIndex)
                                        onNotify("Baris dipotong")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hapus baris") },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.deleteCurrentLine(tfv.text, tfv.selection.start)
                                        pushEdit(res.text, res.cursorIndex)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Baris kosong") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.insertBlankLineBelow(tfv.text, tfv.selection.start)
                                        pushEdit(res.text, res.cursorIndex)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Ganti baris") },
                                    leadingIcon = { Icon(Icons.Rounded.FindReplace, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        showReplaceLineDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Duplikat baris") },
                                    leadingIcon = { Icon(Icons.Rounded.FileCopy, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.duplicateCurrentLine(tfv.text, tfv.selection.start)
                                        pushEdit(res.text, res.cursorIndex)
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Ubah ke huruf besar") },
                                    leadingIcon = { Icon(Icons.Rounded.KeyboardArrowUp, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.transformCurrentLineCase(tfv.text, tfv.selection.start, true)
                                        pushEdit(res.text, res.cursorIndex)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Ubah ke huruf kecil") },
                                    leadingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.transformCurrentLineCase(tfv.text, tfv.selection.start, false)
                                        pushEdit(res.text, res.cursorIndex)
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Tingkatkan indentasi") },
                                    leadingIcon = { Icon(Icons.Rounded.FormatIndentIncrease, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.indentCurrentLine(tfv.text, tfv.selection.start)
                                        pushEdit(res.text, res.cursorIndex)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Kurangi indentasi") },
                                    leadingIcon = { Icon(Icons.Rounded.FormatIndentDecrease, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.outdentCurrentLine(tfv.text, tfv.selection.start)
                                        pushEdit(res.text, res.cursorIndex)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Alihkan komentar") },
                                    leadingIcon = { Icon(Icons.Rounded.Code, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val res = EditorCommandEngine.toggleCommentCurrentLine(tfv.text, tfv.selection.start, filePath)
                                        pushEdit(res.text, res.cursorIndex)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Format ulang kode") },
                                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null) },
                                    onClick = {
                                        showPencilMenu = false
                                        val formatted = EditorCommandEngine.reformatCode(tfv.text, filePath)
                                        pushEdit(formatted, 0)
                                        onNotify("Kode diformat ulang")
                                    }
                                )
                            }
                        }

                        // Overflow ⋮ Menu
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("fs_editor_overflow_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Menu Lainnya",
                                    tint = Color(0xFFD0DDD3)
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                // File group
                                Text(
                                    text = "FILE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                                DropdownMenuItem(
                                    text = { Text("Simpan sebagai") },
                                    leadingIcon = { Icon(Icons.Rounded.SaveAs, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showSaveAsDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Muat ulang file") },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        val reloaded = onReload?.invoke() ?: initialText
                                        pushEdit(reloaded, 0)
                                        onNotify("File dimuat ulang")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Info File") },
                                    leadingIcon = { Icon(Icons.Rounded.Info, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showStatsInsideInfo = false
                                        showFileInfoDialog = true
                                    }
                                )
                                HorizontalDivider()
                                // Navigasi & Tampilan group
                                Text(
                                    text = "NAVIGASI & TAMPILAN",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                                DropdownMenuItem(
                                    text = { Text("Mencari") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        findVisible = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Posisi sebelumnya") },
                                    leadingIcon = { Icon(Icons.Rounded.ChevronLeft, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (matches.isNotEmpty()) jumpToMatch(activeMatchIndex - 1)
                                        else if (bookmarks.isNotEmpty()) {
                                            val prev = bookmarks.lastOrNull { it < currentLineIndex } ?: bookmarks.last()
                                            val off = EditorCommandEngine.lineStartForIndex(tfv.text, prev)
                                            tfv = tfv.copy(selection = TextRange(off))
                                            scrollToOffset(off)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Posisi berikutnya") },
                                    leadingIcon = { Icon(Icons.Rounded.ChevronRight, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (matches.isNotEmpty()) jumpToMatch(activeMatchIndex + 1)
                                        else if (bookmarks.isNotEmpty()) {
                                            val next = bookmarks.firstOrNull { it > currentLineIndex } ?: bookmarks.first()
                                            val off = EditorCommandEngine.lineStartForIndex(tfv.text, next)
                                            tfv = tfv.copy(selection = TextRange(off))
                                            scrollToOffset(off)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Langsung ke baris") },
                                    leadingIcon = { Icon(Icons.Rounded.VerticalAlignCenter, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showGoToLineDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (wordWrap) "Bungkus kata: AKTIF" else "Bungkus kata: NONAKTIF") },
                                    leadingIcon = { Icon(Icons.Rounded.WrapText, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        wordWrap = !wordWrap
                                        onWordWrapDefaultChanged(wordWrap)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (readOnly) "Mode hanya baca: AKTIF" else "Mode hanya baca: NONAKTIF") },
                                    leadingIcon = { Icon(if (readOnly) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        readOnly = !readOnly
                                        onNotify(if (readOnly) "Mode hanya baca aktif" else "Mode edit aktif")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Preferensi") },
                                    leadingIcon = { Icon(Icons.Rounded.Tune, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showPrefsDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Tutup file") },
                                    leadingIcon = { Icon(Icons.Rounded.Close, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (hasUnsaved && onCloseWithUnsaved != null) {
                                            onCloseWithUnsaved(tfv.text)
                                        } else {
                                            onExitFullscreen(tfv.text)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = borderCol)
                }
            }

            // ===== CODE EDITOR AREA WITH TWO-LAYER HIGHLIGHT =====
            val codeStyle = TextStyle(
                color = Color(0xFFE6EFE8),
                fontFamily = FontFamily.Monospace,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.48f).sp
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(verticalScroll)
                    .then(if (!wordWrap) Modifier.horizontalScroll(horizontalScroll) else Modifier)
                    .padding(vertical = 8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    if (showLineNumbers) {
                        val gutterText = remember(lineCount) {
                            (1..lineCount).joinToString("\n")
                        }
                        Text(
                            text = gutterText,
                            style = codeStyle.copy(color = Color(0xFF6A8072)),
                            modifier = Modifier
                                .padding(start = 8.dp, end = 8.dp)
                                .widthIn(min = 28.dp)
                        )
                    }
                    BasicTextField(
                        value = tfv,
                        onValueChange = { next ->
                            if (!readOnly) {
                                if (next.text != tfv.text) {
                                    undoStack.add(tfv)
                                    if (undoStack.size > 120) undoStack.removeAt(0)
                                    redoStack.clear()
                                }
                                tfv = next
                            } else {
                                tfv = tfv.copy(selection = next.selection)
                            }
                        },
                        textStyle = codeStyle,
                        cursorBrush = SolidColor(Color(0xFF81C784)),
                        readOnly = readOnly,
                        onTextLayout = { textLayoutResult = it },
                        modifier = Modifier
                            .then(if (wordWrap) Modifier.weight(1f) else Modifier.widthIn(min = 600.dp))
                            .padding(end = 12.dp)
                            .drawBehind {
                                val layout = textLayoutResult ?: return@drawBehind
                                // Active line tint (either cursor line or active match line)
                                val activeLine = if (activeMatchIndex in matches.indices) {
                                    matches[activeMatchIndex].lineIndex
                                } else {
                                    currentLineIndex
                                }
                                if (activeLine in 0 until layout.lineCount) {
                                    val top = layout.getLineTop(activeLine)
                                    val bottom = layout.getLineBottom(activeLine)
                                    drawRect(
                                        color = activeLineTint,
                                        topLeft = Offset(0f, top),
                                        size = Size(size.width, bottom - top)
                                    )
                                }
                                // Two-layer green search highlights
                                matches.forEachIndexed { idx, m ->
                                    val safeStart = m.start.coerceIn(0, layout.layoutInput.text.length)
                                    val safeEnd = m.endExclusive.coerceIn(safeStart, layout.layoutInput.text.length)
                                    if (safeStart < safeEnd) {
                                        val isCurrent = idx == activeMatchIndex
                                        val color = if (isCurrent) activeMatchGreen else dimMatchGreen
                                        val startLine = layout.getLineForOffset(safeStart)
                                        val endLine = layout.getLineForOffset((safeEnd - 1).coerceAtLeast(safeStart))
                                        for (ln in startLine..endLine) {
                                            val lineStartOff = if (ln == startLine) safeStart else layout.getLineStart(ln)
                                            val lineEndOff = if (ln == endLine) safeEnd else layout.getLineEnd(ln, visibleEnd = true)
                                            val leftBox = layout.getBoundingBox(lineStartOff)
                                            val rightBox = layout.getBoundingBox((lineEndOff - 1).coerceAtLeast(lineStartOff))
                                            val rectLeft = minOf(leftBox.left, rightBox.left)
                                            val rectRight = maxOf(leftBox.right, rightBox.right)
                                            drawRect(
                                                color = color,
                                                topLeft = Offset(rectLeft, layout.getLineTop(ln) + 1f),
                                                size = Size(
                                                    (rectRight - rectLeft).coerceAtLeast(4f),
                                                    (layout.getLineBottom(ln) - layout.getLineTop(ln) - 2f).coerceAtLeast(4f)
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            .testTag("fs_editor_text_field")
                    )
                }
            }

            // ===== 1-LINE EXPANDABLE FIND & REPLACE BAR =====
            AnimatedVisibility(visible = findVisible) {
                Surface(
                    color = toolbarBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fs_editor_find_replace_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Compact Find Input Row with right arrow (history / Match Case / Regex)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = findQuery,
                                onValueChange = { findQuery = it },
                                placeholder = {
                                    Text("Menemukan ...", color = Color(0xFF9EB5A5), fontSize = 13.sp)
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = Color(0xFFE5EFE8), fontSize = 13.sp),
                                trailingIcon = {
                                    Box {
                                        IconButton(
                                            onClick = { showFindOptionsMenu = true },
                                            modifier = Modifier.testTag("fs_find_options_arrow")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowDropDown,
                                                contentDescription = "Riwayat & Opsi Pencarian",
                                                tint = Color(0xFFB7C9BC)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showFindOptionsMenu,
                                            onDismissRequest = { showFindOptionsMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(if (matchCase) "✓ Match Case (Aktif)" else "Match Case") },
                                                onClick = {
                                                    matchCase = !matchCase
                                                    showFindOptionsMenu = false
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (useRegex) "✓ Regex (Aktif)" else "Regex") },
                                                onClick = {
                                                    useRegex = !useRegex
                                                    showFindOptionsMenu = false
                                                }
                                            )
                                            if (searchHistory.isNotEmpty()) {
                                                HorizontalDivider()
                                                Text(
                                                    text = "RIWAYAT PENCARIAN",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                                )
                                                searchHistory.forEach { hist ->
                                                    DropdownMenuItem(
                                                        text = { Text(hist, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                        leadingIcon = { Icon(Icons.Rounded.History, null) },
                                                        onClick = {
                                                            findQuery = hist
                                                            showFindOptionsMenu = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF81C784),
                                    unfocusedBorderColor = borderCol,
                                    focusedContainerColor = editorBg,
                                    unfocusedContainerColor = editorBg
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("fs_find_input")
                            )
                        }

                        // Expandable Replace Input
                        AnimatedVisibility(visible = replaceExpanded) {
                            OutlinedTextField(
                                value = replaceQuery,
                                onValueChange = { replaceQuery = it },
                                placeholder = {
                                    Text("Ganti dengan ...", color = Color(0xFF9EB5A5), fontSize = 13.sp)
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = Color(0xFFE5EFE8), fontSize = 13.sp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF81C784),
                                    unfocusedBorderColor = borderCol,
                                    focusedContainerColor = editorBg,
                                    unfocusedContainerColor = editorBg
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("fs_replace_input")
                            )
                        }

                        // Action row: SEBELUMNYA | LANJUT | MENGGANTI | SEMUA | ⋮
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = { jumpToMatch(if (activeMatchIndex <= 0) matches.lastIndex else activeMatchIndex - 1) },
                                enabled = matches.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fs_find_prev_button")
                            ) {
                                Text("SEBELUMNYA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = { jumpToMatch(activeMatchIndex + 1) },
                                enabled = matches.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fs_find_next_button")
                            ) {
                                Text("LANJUT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = {
                                    if (!replaceExpanded) {
                                        replaceExpanded = true
                                    } else if (activeMatchIndex in matches.indices && !readOnly) {
                                        val m = matches[activeMatchIndex]
                                        val replaced = EditorCommandEngine.replaceSingleMatch(tfv.text, m, replaceQuery)
                                        pushEdit(replaced, m.start + replaceQuery.length)
                                        onRecordSearchHistory(findQuery)
                                    } else if (matches.isNotEmpty()) {
                                        jumpToMatch(0)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fs_find_replace_button")
                            ) {
                                Text(
                                    "MENGGANTI",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (replaceExpanded) Color(0xFF81C784) else MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(
                                onClick = {
                                    if (findQuery.isNotEmpty() && !readOnly) {
                                        val (nextText, count) = EditorCommandEngine.replaceAllMatches(
                                            text = tfv.text,
                                            query = findQuery,
                                            replacement = replaceQuery,
                                            matchCase = matchCase,
                                            useRegex = useRegex
                                        )
                                        if (count > 0) {
                                            pushEdit(nextText, 0)
                                            onRecordSearchHistory(findQuery)
                                            onNotify("$count kecocokan diganti")
                                        } else {
                                            onNotify("Tidak ada kecocokan")
                                        }
                                    }
                                },
                                enabled = replaceExpanded && matches.isNotEmpty() && !readOnly,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fs_find_replace_all_button")
                            ) {
                                Text("SEMUA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Box {
                                IconButton(
                                    onClick = { showFindMoreMenu = true },
                                    modifier = Modifier.testTag("fs_find_more_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Opsi Find & Replace",
                                        tint = Color(0xFFB7C9BC)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showFindMoreMenu,
                                    onDismissRequest = { showFindMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (matchCase) "✓ Match Case" else "Match Case") },
                                        onClick = { matchCase = !matchCase; showFindMoreMenu = false }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (useRegex) "✓ Regex" else "Regex") },
                                        onClick = { useRegex = !useRegex; showFindMoreMenu = false }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Tutup panel Cari") },
                                        onClick = { findVisible = false; showFindMoreMenu = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ===== SYMBOL BAR ABOVE KEYBOARD =====
            Surface(
                color = Color(0xFF19201C),
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorCommandEngine.SYMBOL_BAR_ITEMS.forEach { sym ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF242E28),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { insertSymbol(sym) }
                                .padding(horizontal = 2.dp)
                                .testTag("fs_symbol_${sym.replace(" ", "_")}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 34.dp, minHeight = 36.dp)
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sym,
                                    color = Color(0xFFDCE7DF),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ===== INFO FILE DIALOG (with Statistics Button) =====
    if (showFileInfoDialog) {
        val lineBreak = remember(tfv.text) { EditorCommandEngine.detectLineBreak(tfv.text) }
        val stats = remember(tfv.text) { EditorCommandEngine.computeStats(tfv.text) }
        AlertDialog(
            onDismissRequest = { showFileInfoDialog = false },
            title = { Text("Info File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Jalur: $filePath", style = MaterialTheme.typography.bodySmall)
                    Text("Charset: $charsetLabel", style = MaterialTheme.typography.bodySmall)
                    Text("Linebreak: ${lineBreak.label}", style = MaterialTheme.typography.bodySmall)
                    if (showStatsInsideInfo) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Statistik Dokumen", style = MaterialTheme.typography.labelLarge)
                        Text("• Jumlah Baris: ${stats.lines}", style = MaterialTheme.typography.bodySmall)
                        Text("• Jumlah Kata: ${stats.words}", style = MaterialTheme.typography.bodySmall)
                        Text("• Jumlah Karakter: ${stats.characters}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFileInfoDialog = false }) { Text("Tutup") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showStatsInsideInfo = !showStatsInsideInfo },
                    modifier = Modifier.testTag("fs_info_stats_button")
                ) {
                    Text("Statistik")
                }
            }
        )
    }

    // ===== GO TO LINE DIALOG =====
    if (showGoToLineDialog) {
        var lineInput by remember { mutableStateOf("${currentLineIndex + 1}") }
        AlertDialog(
            onDismissRequest = { showGoToLineDialog = false },
            title = { Text("Langsung ke Baris") },
            text = {
                OutlinedTextField(
                    value = lineInput,
                    onValueChange = { lineInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nomor baris (1–$lineCount)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = (lineInput.toIntOrNull() ?: 1).coerceIn(1, lineCount) - 1
                    val off = EditorCommandEngine.lineStartForIndex(tfv.text, target)
                    tfv = tfv.copy(selection = TextRange(off))
                    scrollToOffset(off)
                    showGoToLineDialog = false
                }) { Text("Lompat") }
            },
            dismissButton = {
                TextButton(onClick = { showGoToLineDialog = false }) { Text("Batal") }
            }
        )
    }

    // ===== REPLACE CURRENT LINE DIALOG =====
    if (showReplaceLineDialog) {
        val (ls, le, _) = remember(tfv.text, tfv.selection) {
            EditorCommandEngine.resolveLineBounds(tfv.text, tfv.selection.start)
        }
        var newLineText by remember { mutableStateOf(tfv.text.substring(ls, le)) }
        AlertDialog(
            onDismissRequest = { showReplaceLineDialog = false },
            title = { Text("Ganti Baris ${currentLineIndex + 1}") },
            text = {
                OutlinedTextField(
                    value = newLineText,
                    onValueChange = { newLineText = it },
                    label = { Text("Isi baris baru") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = EditorCommandEngine.replaceCurrentLine(tfv.text, tfv.selection.start, newLineText)
                    pushEdit(res.text, res.cursorIndex)
                    showReplaceLineDialog = false
                }) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = { showReplaceLineDialog = false }) { Text("Batal") }
            }
        )
    }

    // ===== SAVE AS DIALOG =====
    if (showSaveAsDialog) {
        var targetName by remember { mutableStateOf(filePath) }
        AlertDialog(
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text("Simpan Sebagai") },
            text = {
                OutlinedTextField(
                    value = targetName,
                    onValueChange = { targetName = it },
                    label = { Text("Jalur / nama file") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = targetName.trim()
                    if (clean.isNotEmpty()) {
                        if (onSaveAs != null) onSaveAs(clean, tfv.text)
                        else onSave(tfv.text)
                        lastSavedText = tfv.text
                        onNotify("Disimpan sebagai $clean")
                    }
                    showSaveAsDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveAsDialog = false }) { Text("Batal") }
            }
        )
    }

    // ===== PREFERENCES DIALOG =====
    if (showPrefsDialog) {
        AlertDialog(
            onDismissRequest = { showPrefsDialog = false },
            title = { Text("Preferensi Editor") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ukuran font: ${fontSizeSp.toInt()} sp", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = fontSizeSp,
                        onValueChange = { fontSizeSp = it },
                        valueRange = 10f..22f,
                        steps = 11
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tampilkan nomor baris")
                        Switch(checked = showLineNumbers, onCheckedChange = { showLineNumbers = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bungkus kata (Word wrap)")
                        Switch(
                            checked = wordWrap,
                            onCheckedChange = {
                                wordWrap = it
                                onWordWrapDefaultChanged(it)
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrefsDialog = false }) { Text("Selesai") }
            }
        )
    }
}
