package com.saiyanhabits.ui.books

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanhabits.GameConfig
import com.saiyanhabits.R
import com.saiyanhabits.SaiyanApp
import com.saiyanhabits.data.BookOwnedEntity
import com.saiyanhabits.domain.Book
import com.saiyanhabits.domain.BookBlock
import com.saiyanhabits.domain.BookRules
import com.saiyanhabits.domain.GradeComparison
import com.saiyanhabits.domain.Mentor
import com.saiyanhabits.domain.ReadingStage
import com.saiyanhabits.ui.components.DbzPanel
import com.saiyanhabits.ui.components.DbzPrimaryButton
import com.saiyanhabits.ui.components.DbzSecondaryButton
import com.saiyanhabits.ui.components.MentorPortrait
import com.saiyanhabits.ui.components.PanelStyle
import com.saiyanhabits.ui.components.SectionLabel
import com.saiyanhabits.ui.components.SubScreen
import com.saiyanhabits.ui.components.TabLabel
import com.saiyanhabits.ui.theme.SaiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Paper = Color(0xFFF6EEDC)
private val Ink = Color(0xFF2B2118)
private val InkDim = Color(0xFF7A6A55)

/** A picture from assets/books/art, if it's been added. */
@Composable
private fun bookArt(name: String): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            listOf("webp", "png").firstNotNullOfOrNull { ext ->
                try {
                    context.assets.open("books/art/$name.$ext").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
    return image
}

/** A cloth colour per genre, for covers without art. */
private fun clothFor(genre: String): Color = when (genre.lowercase()) {
    "history" -> Color(0xFF6B1414)
    "myth" -> Color(0xFF1B4D2E)
    "romance" -> Color(0xFFB0306A)
    "memoir" -> Color(0xFF8A5A1F)
    "mystery" -> Color(0xFF1E2A44)
    "poetry", "philosophy" -> Color(0xFF2F4A3A)
    "cookbook" -> Color(0xFFB5541C)
    "travel guide" -> Color(0xFF1F6E8C)
    "field guide" -> Color(0xFF4E7A2A)
    "study guide", "training manual" -> Color(0xFF3B2F6B)
    "diary" -> Color(0xFF1A1A1A)
    "self-help" -> Color(0xFFC79A12)
    "comedy" -> Color(0xFF2F7FD0)
    "propaganda pamphlet" -> Color(0xFFB71C1C)
    "satire" -> Color(0xFF2E7D32)
    "letters" -> Color(0xFF7A5C3A)
    else -> Color(0xFF4A3B2A)
}

/** A book's cover: the art if added (or a cloth cover), with the title, subtitle and author on a strip at the bottom. */
@Composable
fun BookCover(book: Book, modifier: Modifier = Modifier, small: Boolean = false) {
    val art = bookArt("cover_${book.id}")
    val cloth = clothFor(book.genre)
    Box(
        modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.horizontalGradient(listOf(cloth.copy(alpha = 0.85f), cloth, cloth.copy(alpha = 0.9f))))
            .border(1.dp, Color(0x55000000), RoundedCornerShape(4.dp)),
    ) {
        if (art != null) {
            Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            // The spine's shadow, so a plain cover still reads as a book.
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0x55000000), 0.06f to Color.Transparent)))
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xE6000000))))
                .padding(horizontal = if (small) 4.dp else 8.dp, vertical = if (small) 4.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                book.title,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (small) 10.sp else 15.sp,
                    color = Color(0xFFFFE9B0),
                    textAlign = TextAlign.Center,
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = if (book.id == "vegeta_journal") "DO NOT READ" else book.subtitle.substringAfter(": ", book.subtitle)
            if (sub.isNotBlank() && !small) {
                Text(sub, style = TextStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 11.sp, color = Color.White, textAlign = TextAlign.Center), maxLines = 2)
            }
            Text(
                book.author,
                style = TextStyle(fontFamily = FontFamily.Serif, fontSize = if (small) 8.sp else 10.sp, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (book.volumeLabel.isNotBlank()) {
            Text(
                "VOL. ${book.volume}",
                style = TextStyle(fontSize = if (small) 8.sp else 10.sp, fontWeight = FontWeight.Black, color = Color(0xFFFFE9B0)),
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(Color(0xAA000000), RoundedCornerShape(3.dp)).padding(horizontal = 4.dp),
            )
        }
    }
}

/** The shop's bookstall: today's three books, 50 Zeni each. */
@Composable
fun BookStall(onOpenLibrary: () -> Unit, onMessage: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val repo = app.bookRepository
    val scope = rememberCoroutineScope()
    val owned by repo.owned.collectAsStateWithLifecycle(initialValue = emptyList())
    val offers by produceState(emptyList<Book>(), owned) { value = repo.offersToday(owned) }
    val total by produceState(0) { value = repo.books().size }
    var confirm by remember { mutableStateOf<Book?>(null) }
    val ownedIds = owned.map { it.bookId }.toSet()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (offers.isEmpty()) Text("You own every book there is. Bulma's looking for more writers.", color = Color.White)
        offers.forEach { b ->
            val have = b.id in ownedIds
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF151230), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF3A3360), RoundedCornerShape(12.dp))
                    .padding(8.dp),
            ) {
                BookCover(b, Modifier.width(64.dp), small = true)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(b.title + if (b.volume > 0) " ${b.volume}" else "", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color.White), maxLines = 2)
                    Text("${b.genre} · ${b.author}", style = TextStyle(fontSize = 11.sp, color = SaiyanColors.Gold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(b.blurb, style = TextStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                if (have) {
                    Text("On your\nshelf", style = TextStyle(fontSize = 11.sp, color = SaiyanColors.Gold, textAlign = TextAlign.Center))
                } else {
                    DbzPrimaryButton(onClick = { confirm = b }) { Text("${GameConfig.BOOK_PRICE}", fontWeight = FontWeight.Black) }
                }
            }
        }
        Text(
            "Three books a day, ${GameConfig.BOOK_PRICE} Zeni each, new ones tomorrow. Books you own never come back. Finish one for ${GameConfig.BOOK_FINISH_ZENI} Zeni and bond with Piccolo.",
            style = TextStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f)),
        )
        DbzSecondaryButton(onClick = onOpenLibrary, modifier = Modifier.fillMaxWidth()) { Text("Your library (${owned.size} of $total)") }
    }
    confirm?.let { b ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(b.title) },
            text = { Text(listOf(b.subtitle, b.volumeLabel).filter { it.isNotBlank() }.joinToString("\n") + "\n\n${b.blurb}\n\nBy ${b.author}. About ${b.minutes} min.\nCosts ${GameConfig.BOOK_PRICE} Zeni.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch {
                        onMessage(
                            when (repo.buy(b.id)) {
                                com.saiyanhabits.data.BookPurchase.BOUGHT -> "It's on your shelf. Happy reading!"
                                com.saiyanhabits.data.BookPurchase.TOO_POOR -> "Not enough Zeni for that one."
                                com.saiyanhabits.data.BookPurchase.ALREADY_OWNED -> "You already own it."
                                com.saiyanhabits.data.BookPurchase.NOT_ON_SALE -> "That one's gone. New books tomorrow."
                            },
                        )
                    }
                }) { Text("Buy") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Not now") } },
        )
    }
}

/** Your shelf: every book you own, with how far you are and your grade. */
@Composable
fun LibraryScreen(onOpen: (String) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val app = LocalContext.current.applicationContext as SaiyanApp
    val repo = app.bookRepository
    val owned by repo.owned.collectAsStateWithLifecycle(initialValue = emptyList())
    val books by produceState(emptyList<Book>()) { value = repo.books() }
    SubScreen(title = "Library", onBack = onBack) {
        Text(
            "${owned.size} of ${books.size} books found. ${owned.count { it.finishedAtMillis != null }} read." + if (com.saiyanhabits.GameConfig.SHOP_OPEN) " New books turn up in the shop each day." else "",
            style = MaterialTheme.typography.bodyMedium,
            color = SaiyanColors.TextDim,
        )
        val mine = books.filter { b -> owned.any { it.bookId == b.id } }
        if (mine.isEmpty()) Text(if (com.saiyanhabits.GameConfig.SHOP_OPEN) "Your shelf is empty. The shop has three books a day." else "Your shelf is empty.", color = Color.White)
        val reading = mine.filter { b -> owned.first { it.bookId == b.id }.let { it.finishedAtMillis == null && it.furthestPage >= 0 } }
        val unread = mine.filter { b -> owned.first { it.bookId == b.id }.furthestPage < 0 }
        val read = mine.filter { b -> owned.first { it.bookId == b.id }.finishedAtMillis != null }
        listOf("Reading" to reading, "Not started" to unread, "Finished" to read).forEach { (label, list) ->
            if (list.isEmpty()) return@forEach
            SectionLabel(label)
            list.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { b ->
                        val state = owned.first { it.bookId == b.id }
                        Column(Modifier.weight(1f).clickable { onOpen(b.id) }) {
                            BookCover(b, Modifier.fillMaxWidth(), small = true)
                            val progress = if (state.finishedAtMillis != null) 1f else ((state.furthestPage + 1).coerceAtLeast(0) / b.pages.size.toFloat())
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                            Text(
                                when {
                                    state.grade.isNotBlank() -> "Your grade: ${state.grade}"
                                    state.finishedAtMillis != null -> "Read · tell Piccolo"
                                    state.furthestPage < 0 -> "New"
                                    else -> "Page ${state.page + 1} of ${b.pages.size}"
                                },
                                style = TextStyle(fontSize = 11.sp, color = SaiyanColors.Gold),
                            )
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Light markdown: **bold** and *italic*. */
private fun styled(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    val bold = Regex("\\*\\*(.+?)\\*\\*")
    val italic = Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)")
    data class Span(val start: Int, val end: Int, val inner: String, val isBold: Boolean)
    val spans = (bold.findAll(text).map { Span(it.range.first, it.range.last + 1, it.groupValues[1], true) } +
        italic.findAll(text).map { Span(it.range.first, it.range.last + 1, it.groupValues[1], false) })
        .sortedBy { it.start }
    for (s in spans) {
        if (s.start < i) continue
        append(text.substring(i, s.start))
        val style = if (s.isBold) SpanStyle(fontWeight = FontWeight.Bold) else SpanStyle(fontStyle = FontStyle.Italic)
        pushStyle(style)
        append(s.inner)
        pop()
        i = s.end
    }
    append(text.substring(i))
}

@Composable
private fun PageBlock(block: BookBlock) {
    val body = TextStyle(fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 26.sp, color = Ink)
    when (block.kind) {
        "h" -> Text(
            block.text,
            style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink),
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
        "li" -> Row(Modifier.padding(start = 8.dp, bottom = 4.dp)) {
            Text("•  ", style = body)
            Text(styled(block.text.removePrefix("- ")), style = body)
        }
        "note" -> Text(styled(block.text), style = body.copy(fontSize = 13.sp, lineHeight = 18.sp, color = InkDim, fontStyle = FontStyle.Italic), modifier = Modifier.padding(bottom = 10.dp))
        "strike" -> Text(styled(block.text), style = body.copy(textDecoration = TextDecoration.LineThrough, color = InkDim), modifier = Modifier.padding(bottom = 12.dp))
        "img" -> {
            val art = bookArt(block.image ?: "")
            if (art != null) {
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(art, contentDescription = block.text, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(4.dp)))
                    Text(block.text, style = body.copy(fontSize = 13.sp, color = InkDim, fontStyle = FontStyle.Italic), modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        else -> Text(styled(block.text), style = body, modifier = Modifier.padding(bottom = 12.dp))
    }
}

/** Reading a book: a page at a time, swipe or tap to turn, and Piccolo on the phone. */
@Composable
fun ReaderScreen(bookId: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val app = context.applicationContext as SaiyanApp
    val repo = app.bookRepository
    val scope = rememberCoroutineScope()
    val book by produceState<Book?>(null, bookId) { value = repo.book(bookId) }
    val owned by repo.owned.collectAsStateWithLifecycle(initialValue = emptyList())
    val state = owned.firstOrNull { it.bookId == bookId }
    var page by remember { mutableIntStateOf(-1) }
    var finished by remember { mutableStateOf<com.saiyanhabits.data.BookFinish?>(null) }
    var calling by remember { mutableStateOf(false) }
    val b = book ?: return
    if (state == null) return
    if (page < 0) page = state.page.coerceIn(0, b.pages.size - 1)
    LaunchedEffect(page) {
        repo.turnTo(bookId, page)?.let { finished = it }
    }
    fun turn(by: Int) {
        page = (page + by).coerceIn(0, b.pages.size - 1)
    }
    val stage = BookRules.stage(maxOf(state.furthestPage, page), b.pages.size, state.finishedAtMillis != null)
    Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = Ink) }
            Column(Modifier.weight(1f)) {
                Text(b.title, style = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(b.subtitle, b.author).filter { it.isNotBlank() }.joinToString(" · "), style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 11.sp, color = InkDim), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = { calling = true }) {
                MentorPortrait(Mentor.PICCOLO, Modifier.size(26.dp))
                Spacer(Modifier.width(4.dp))
                Text("Call", color = Ink)
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(page) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onDragEnd = { if (dx < -80) turn(1) else if (dx > 80) turn(-1) },
                    ) { _, d -> dx += d }
                },
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 12.dp),
            ) {
                if (page == 0) {
                    BookCover(b, Modifier.fillMaxWidth(0.55f).align(Alignment.CenterHorizontally).padding(bottom = 16.dp))
                }
                b.pages[page].forEach { PageBlock(it) }
                if (page == b.pages.size - 1) {
                    Text("— The End —", style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 16.sp, color = InkDim, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            TextButton(onClick = { turn(-1) }, enabled = page > 0) { Text("‹ Back", color = Ink) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Page ${page + 1} of ${b.pages.size}", style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 13.sp, color = InkDim))
                LinearProgressIndicator(progress = { (page + 1) / b.pages.size.toFloat() }, modifier = Modifier.fillMaxWidth(0.7f).padding(top = 4.dp), color = Color(0xFF8A5A1F), trackColor = Color(0xFFE2D5B8))
            }
            TextButton(onClick = { turn(1) }, enabled = page < b.pages.size - 1) { Text("Next ›", color = Ink) }
        }
    }
    finished?.let { f ->
        AlertDialog(
            onDismissRequest = { finished = null },
            title = { Text("Finished!") },
            text = { Text("You read ${b.title}${if (b.volume > 0) " (volume ${b.volume})" else ""}.\n\n+${f.zeni} Zeni, +${f.bondXp} bond with Piccolo.\n\nCall Piccolo to hear what he thought, and tell him your grade.") },
            confirmButton = { TextButton(onClick = { finished = null; calling = true }) { Text("Call Piccolo") } },
            dismissButton = { TextButton(onClick = { finished = null }) { Text("Later") } },
        )
    }
    if (calling) {
        PiccoloBookCall(b, state, stage, onDone = { calling = false })
    }
}

/**
 * Piccolo on a book: his take at the start, midway, or at the end; once
 * you've finished, he asks for your grade and compares it with his.
 */
@Composable
private fun PiccoloBookCall(book: Book, state: BookOwnedEntity, stage: ReadingStage, onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val scope = rememberCoroutineScope()
    var grade by remember { mutableStateOf(state.grade.ifBlank { null }) }
    LaunchedEffect(stage) { app.bookRepository.markHeard(book.id, stage) }
    val take = book.piccolo
    AlertDialog(
        onDismissRequest = onDone,
        icon = { MentorPortrait(Mentor.PICCOLO, Modifier.size(56.dp)) },
        title = {
            Text(
                when (stage) {
                    ReadingStage.START -> "Piccolo: just started"
                    ReadingStage.MID -> "Piccolo: halfway"
                    ReadingStage.END -> "Piccolo: finished"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "“" + when (stage) {
                        ReadingStage.START -> take.start
                        ReadingStage.MID -> take.mid
                        ReadingStage.END -> take.end
                    } + "”",
                )
                if (stage == ReadingStage.END) {
                    val g = grade
                    if (g == null) {
                        Text("“Well? What do you grade it?”", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BookRules.GRADES.forEach { option ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        grade = option
                                        scope.launch { app.bookRepository.setGrade(book.id, option) }
                                    },
                                    label = { Text(option, fontWeight = FontWeight.Black) },
                                )
                            }
                        }
                    } else {
                        Text("You: $g   ·   Piccolo: ${take.grade}", fontWeight = FontWeight.Black, color = SaiyanColors.Gold)
                        Text(
                            "“" + when (BookRules.compare(g, take.grade)) {
                                GradeComparison.HIGHER -> take.higher
                                GradeComparison.LOWER -> take.lower
                                GradeComparison.SAME -> take.same
                            } + "”",
                        )
                    }
                } else {
                    Text(
                        if (stage == ReadingStage.START) "Call again once you're halfway." else "Call again when you've finished it.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Hang up") } },
    )
}

/** On the home screen while you're partway through a book. */
@Composable
fun ReadingHomeCard(onOpen: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as SaiyanApp
    val owned by app.bookRepository.owned.collectAsStateWithLifecycle(initialValue = emptyList())
    val current = owned.filter { it.finishedAtMillis == null && it.furthestPage >= 0 }.maxByOrNull { it.furthestPage } ?: return
    val book by produceState<Book?>(null, current.bookId) { value = app.bookRepository.book(current.bookId) }
    val b = book ?: return
    DbzPanel(onClick = { onOpen(b.id) }, style = PanelStyle.Blue, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BookCover(b, Modifier.width(44.dp), small = true)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                TabLabel("Reading")
                Text(b.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Page ${current.page + 1} of ${b.pages.size}", style = MaterialTheme.typography.bodySmall, color = SaiyanColors.Gold)
            }
        }
    }
}
