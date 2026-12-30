package com.kino.tv.feature.books

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoCircleIconButton
import com.kino.tv.core.designsystem.components.KinoFilterChip
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.util.zip.ZipFile

private sealed interface BookPageContent {
    data class RenderedBitmap(val bitmap: ImageBitmap) : BookPageContent
    data class EditorialText(val heading: String, val body: String) : BookPageContent
}

/**
 * 10-Foot TV Book & Comic Reader supporting Jellyfin CBZ (ZIP image archives) and native PDF
 * via Android PdfRenderer, with 1-page or 16:9 2-page spread toggle and D-pad page turning.
 */
@Composable
fun BookReaderScreen(
    session: KinoSession,
    repository: MediaRepository,
    item: BaseItemDto,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pages by remember(item.id) { mutableStateOf<List<BookPageContent>>(emptyList()) }
    var pageIndex by remember(item.id) { mutableIntStateOf(0) }
    var doublePageSpread by remember { mutableStateOf(true) }
    var isLoading by remember(item.id) { mutableStateOf(true) }
    var errorMsg by remember(item.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(item.id) {
        isLoading = true
        errorMsg = null
        runCatching {
            if (session.isDemo) {
                listOf(
                    BookPageContent.EditorialText(
                        "${item.name} — Couverture",
                        item.overview ?: "Édition numérique prête pour lecture grand écran."
                    ),
                    BookPageContent.EditorialText(
                        "Chapitre I",
                        "La lecture sur téléviseur 16:9 tire parti de l'affichage en double page façon album relié. Utilise les flèches Gauche/Droite de la télécommande pour tourner les planches."
                    ),
                    BookPageContent.EditorialText(
                        "Chapitre II",
                        "Avec un serveur Jellyfin connecté, Kino télécharge automatiquement les fichiers CBZ/ZIP et PDF depuis /Items/{id}/Download et les affiche en pleine définition."
                    ),
                    BookPageContent.EditorialText(
                        "Notes d'édition",
                        "Format : ${(item.container ?: "CBZ / PDF").uppercase()}  ·  Auteurs : ${item.artists.joinToString(", ").ifBlank { "Catalogue" }}"
                    )
                )
            } else {
                loadJellyfinBookPages(context.cacheDir, session, repository, item)
            }
        }.onSuccess { loaded ->
            pages = loaded
        }.onFailure { err ->
            errorMsg = err.message ?: "Impossible d'ouvrir ce livre ou cette bande dessinée."
        }
        isLoading = false
    }

    val step = if (doublePageSpread) 2 else 1
    val rootFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { rootFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KinoPalette.Canvas)
            .focusRequester(rootFocus)
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (pageIndex + step < pages.size) pageIndex += step
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        pageIndex = (pageIndex - step).coerceAtLeast(0)
                        true
                    }
                    KeyEvent.KEYCODE_BACK -> {
                        onBack()
                        true
                    }
                    else -> false
                }
            }
            .focusable()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Minimal Reader Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KinoPalette.Surface1)
                    .padding(horizontal = 40.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    KinoCircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Fermer", onClick = onBack)
                    Column {
                        Text(text = item.name, style = KinoTheme.typography.headlineSection)
                        if (pages.isNotEmpty()) {
                            Text(
                                text = "Page ${pageIndex + 1} / ${pages.size}",
                                style = KinoTheme.typography.techSpec.copy(color = KinoPalette.Brass)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    KinoFilterChip(
                        label = if (doublePageSpread) "Double page" else "Page simple",
                        selected = doublePageSpread,
                        leadingIcon = Icons.Rounded.AutoStories,
                        onClick = { doublePageSpread = !doublePageSpread }
                    )
                    KinoCircleIconButton(Icons.Rounded.ChevronLeft, "Précédente", onClick = {
                        pageIndex = (pageIndex - step).coerceAtLeast(0)
                    })
                    KinoCircleIconButton(Icons.Rounded.ChevronRight, "Suivante", onClick = {
                        if (pageIndex + step < pages.size) pageIndex += step
                    })
                }
            }

            // Reading Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp)
            ) {
                when {
                    isLoading -> Text("Préparation des planches...", style = KinoTheme.typography.metaLine)
                    errorMsg != null -> Text(errorMsg!!, style = KinoTheme.typography.bodyOverview)
                    pages.isEmpty() -> Text("Aucune page détectée dans ce fichier.", style = KinoTheme.typography.bodyOverview)
                    else -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            RenderBookPage(
                                page = pages[pageIndex],
                                modifier = Modifier
                                    .weight(1f, fill = doublePageSpread)
                                    .fillMaxHeight()
                            )
                            if (doublePageSpread && pageIndex + 1 < pages.size) {
                                RenderBookPage(
                                    page = pages[pageIndex + 1],
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderBookPage(page: BookPageContent, modifier: Modifier = Modifier) {
    when (page) {
        is BookPageContent.RenderedBitmap -> {
            Image(
                bitmap = page.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black)
            )
        }
        is BookPageContent.EditorialText -> {
            Column(
                modifier = modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF17181C))
                    .border(1.dp, KinoPalette.Hairline, RoundedCornerShape(8.dp))
                    .padding(36.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Box(modifier = Modifier.width(28.dp).height(2.dp).background(KinoPalette.Brass))
                Spacer(Modifier.height(16.dp))
                Text(text = page.heading, style = KinoTheme.typography.displayScreen)
                Spacer(Modifier.height(18.dp))
                Text(text = page.body, style = KinoTheme.typography.bodyOverview)
            }
        }
    }
}

private suspend fun loadJellyfinBookPages(
    cacheDir: File,
    session: KinoSession,
    repository: MediaRepository,
    item: BaseItemDto
): List<BookPageContent> = withContext(Dispatchers.IO) {
    val downloadUrl = repository.apiClient.downloadItemUrl(session, item.id)
    val ext = item.container?.lowercase()?.ifBlank { "bin" } ?: "bin"
    val outFile = File(cacheDir, "kino_book_${item.id}.$ext")

    val client = com.kino.tv.core.network.JellyfinApiClient.defaultHttpClient()
    val request = Request.Builder()
        .url(downloadUrl)
        .header("Authorization", repository.apiClient.authHeader(session.accessToken))
        .get()
        .build()

    client.newCall(request).execute().use { resp ->
        if (!resp.isSuccessful) error("Téléchargement impossible (HTTP ${resp.code})")
        resp.body?.byteStream()?.use { input ->
            outFile.outputStream().use { output -> input.copyTo(output) }
        }
    }

    when {
        ext == "pdf" || item.path?.endsWith(".pdf", true) == true -> renderPdfPages(outFile)
        ext == "cbz" || ext == "zip" || item.path?.endsWith(".cbz", true) == true -> renderCbzPages(outFile)
        else -> listOf(
            BookPageContent.EditorialText(
                item.name,
                item.overview ?: "Format « .$ext » téléchargé. Le rendu natif supporte directement les fichiers CBZ/ZIP et PDF."
            )
        )
    }
}

private fun renderPdfPages(file: File): List<BookPageContent> {
    val result = mutableListOf<BookPageContent>()
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { renderer ->
            val maxPages = minOf(renderer.pageCount, 40)
            for (i in 0 until maxPages) {
                renderer.openPage(i).use { page ->
                    val bmp = Bitmap.createBitmap(
                        (page.width * 1.5f).toInt().coerceAtMost(1400),
                        (page.height * 1.5f).toInt().coerceAtMost(1800),
                        Bitmap.Config.ARGB_8888
                    )
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    result += BookPageContent.RenderedBitmap(bmp.asImageBitmap())
                }
            }
        }
    }
    return result
}

private fun renderCbzPages(file: File): List<BookPageContent> {
    val result = mutableListOf<BookPageContent>()
    ZipFile(file).use { zip ->
        val entries = zip.entries().toList()
            .filter { !it.isDirectory && it.name.lowercase().let { n -> n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp") } }
            .sortedBy { it.name }
            .take(60)
        for (entry in entries) {
            zip.getInputStream(entry).use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                if (bmp != null) {
                    result += BookPageContent.RenderedBitmap(bmp.asImageBitmap())
                }
            }
        }
    }
    return result
}
