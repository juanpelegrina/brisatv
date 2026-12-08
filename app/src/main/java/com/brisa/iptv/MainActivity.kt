package com.brisa.iptv

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

private val Night = Color(0xFF0B1020)
private val Surface = Color(0xFF171E32)
private val Mint = Color(0xFF65E6C5)
private val Soft = Color(0xFFA8B3CA)

data class Channel(val name: String, val url: String, val group: String, val logo: String)

fun parseM3u(text: String): List<Channel> {
    val out = mutableListOf<Channel>()
    var name = ""; var group = "General"; var logo = ""
    val attribute = Regex("([\\w-]+)=\"([^\"]*)\"")
    text.lineSequence().map { it.trim() }.forEach { line ->
        when {
            line.startsWith("#EXTINF", true) -> {
                val attrs = attribute.findAll(line).associate { it.groupValues[1] to it.groupValues[2] }
                name = line.substringAfterLast(',', "Canal").trim().ifBlank { attrs["tvg-name"] ?: "Canal" }
                group = attrs["group-title"].orEmpty().ifBlank { "General" }
                logo = attrs["tvg-logo"].orEmpty()
            }
            line.isNotEmpty() && !line.startsWith("#") -> {
                if (line.startsWith("http://") || line.startsWith("https://")) out += Channel(name.ifBlank { "Canal ${out.size+1}" }, line, group, logo)
                name = ""; group = "General"; logo = ""
            }
        }
    }
    return out
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("brisa", MODE_PRIVATE)
        setContent {
            val scope = rememberCoroutineScope()
            var channels by remember { mutableStateOf(emptyList<Channel>()) }
            var source by remember { mutableStateOf(prefs.getString("source", "") ?: "") }
            var query by remember { mutableStateOf("") }
            var favoritesOnly by remember { mutableStateOf(false) }
            var selectedGroup by remember { mutableStateOf("Todos") }
            var playing by remember { mutableStateOf<Channel?>(null) }
            var loading by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf("") }
            val favorites = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("favorites", emptySet()) ?: emptySet()) } }
            fun load(content: String) { channels = parseM3u(content); selectedGroup = "Todos"; error = if (channels.isEmpty()) "No se encontraron canales HTTP/HTTPS válidos." else "" }
            fun loadUrl(url: String) {
                if (url.isBlank()) { error = "Introduce la URL de tu lista M3U"; return }
                scope.launch {
                    loading = true; error = ""
                    try {
                        val content = withContext(Dispatchers.IO) { (URL(url).openConnection().apply { connectTimeout = 12000; readTimeout = 15000 }).getInputStream().bufferedReader().use { it.readText() } }
                        load(content)
                        prefs.edit().putString("source", url).apply()
                    } catch (e: Exception) { error = "No se pudo cargar la lista: ${e.localizedMessage}" }
                    finally { loading = false }
                }
            }
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    try { contentResolver.openInputStream(uri)?.bufferedReader()?.use { load(it.readText()) } }
                    catch (e: Exception) { error = "No se pudo leer el archivo: ${e.localizedMessage}" }
                }
            }
            val groups = remember(channels) { listOf("Todos") + channels.map { it.group }.distinct().sorted() }
            val shown = channels.filter { c -> (!favoritesOnly || favorites.contains(c.url)) && (selectedGroup == "Todos" || c.group == selectedGroup) && c.name.contains(query, true) }
            MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Night, surface = Surface, onSurface = Color.White)) {
                Column(Modifier.fillMaxSize().background(Night).statusBarsPadding().navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LiveTv, null, tint = Mint, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(10.dp))
                        Column { Text("BRISA", fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp); Text("Tu televisión, a tu manera", fontSize = 12.sp, color = Soft) }
                        Spacer(Modifier.weight(1f))
                        Text("IPTV", color = Mint, fontWeight = FontWeight.Bold)
                    }
                    if (playing != null) {
                        val current = playing!!
                        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(18.dp)) {
                            Column {
                                key(current.url) {
                                    val player = remember(current.url) { ExoPlayer.Builder(this@MainActivity).build().apply { setMediaItem(MediaItem.fromUri(current.url)); prepare(); playWhenReady = true } }
                                    DisposableEffect(player) { onDispose { player.release() } }
                                    AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } }, modifier = Modifier.fillMaxWidth().height(220.dp))
                                }
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(current.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { playing = null }) { Icon(Icons.Default.Close, "Cerrar reproductor") }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Añade tu lista", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(source, { source = it }, Modifier.fillMaxWidth(), placeholder = { Text("https://servidor/lista.m3u", color = Soft) }, label = { Text("URL M3U") }, singleLine = true)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { loadUrl(source) }, modifier = Modifier.weight(1f), enabled = !loading) { Icon(Icons.Default.Link, null); Spacer(Modifier.width(5.dp)); Text("Cargar URL") }
                                OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(5.dp)); Text("Archivo") }
                            }
                            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                            if (error.isNotBlank()) Text(error, color = Color(0xFFFFA7A7), modifier = Modifier.padding(top = 10.dp), fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Canales", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp)); Text("${shown.size}", color = Soft)
                        Spacer(Modifier.weight(1f))
                        FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Favoritos") }, leadingIcon = { Icon(Icons.Default.Star, null, modifier = Modifier.size(18.dp)) })
                    }
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text("Buscar canal") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().padding(start = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(groups) { g -> FilterChip(selected = selectedGroup == g, onClick = { selectedGroup = g }, label = { Text(g, maxLines = 1) }) }
                    }
                    if (shown.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.TvOff, null, tint = Soft, modifier = Modifier.size(54.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(if (channels.isEmpty()) "Carga una lista para empezar" else "No hay canales en esta selección", color = Soft)
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(shown, key = { it.url + it.name }) { c ->
                                Card(onClick = { playing = c }, colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(14.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(46.dp).background(Color(0xFF25334B), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayArrow, null, tint = Mint) }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) { Text(c.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(c.group, fontSize = 12.sp, color = Soft, maxLines = 1) }
                                        IconButton(onClick = {
                                            if (favorites.contains(c.url)) favorites.remove(c.url) else favorites.add(c.url)
                                            prefs.edit().putStringSet("favorites", favorites.toSet()).apply()
                                        }) { Icon(if (favorites.contains(c.url)) Icons.Default.Star else Icons.Default.StarBorder, "Favorito", tint = if (favorites.contains(c.url)) Mint else Soft) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
