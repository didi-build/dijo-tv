package com.dijo.spike.compose

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text
import com.dijo.spike.kit.AppRepo
import com.dijo.spike.kit.SpikeMetrics
import com.dijo.spike.kit.TvApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Prototype N: the same screen as H, fully native with Compose for TV. */
class MainActivity : ComponentActivity() {
    private lateinit var metrics: SpikeMetrics

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        metrics = SpikeMetrics(this, "N · native (Compose for TV)")
        metrics.onCreate()
        val repo = AppRepo(this)
        setContent {
            LauncherScreen(
                repo = repo,
                onReady = { metrics.contentReady() },
                onLaunch = { intent -> intent?.let { startActivity(it) } },
            )
        }
        metrics.attach()
        onBackPressedDispatcher.addCallback(this) { }
    }

    override fun onRestart() { super.onRestart(); metrics.onRestart() }
    override fun onResume() { super.onResume(); metrics.onResume() }
    override fun onPause() { metrics.onPause(); super.onPause() }
}

private class AppTile(val app: TvApp, val image: ImageBitmap)

private val CardShape = RoundedCornerShape(10.dp)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun LauncherScreen(repo: AppRepo, onReady: () -> Unit, onLaunch: (Intent?) -> Unit) {
    val apps by produceState<List<AppTile>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            repo.list().map { AppTile(it, repo.card(it.pkg).asImageBitmap()) }
        }
    }
    val firstCard = remember { FocusRequester() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(
            painter = painterResource(R.drawable.bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .15f),
                    .55f to Color.Black.copy(alpha = .55f),
                    1f to Color.Black.copy(alpha = .8f),
                ),
            ),
        )
        Column(Modifier.fillMaxSize()) {
            Header()
            val list = apps
            if (list != null) {
                LazyColumn(
                    contentPadding = PaddingValues(top = 24.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item {
                        CardRow("Apps") {
                            items(list, key = { it.app.pkg }) { tile ->
                                val mod = if (tile === list.firstOrNull()) Modifier.focusRequester(firstCard) else Modifier
                                SpikeCard(mod, onClick = { onLaunch(repo.launchIntent(tile.app.pkg)) }) {
                                    Image(tile.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    Box(
                                        Modifier.fillMaxSize().background(
                                            Brush.verticalGradient(.55f to Color.Transparent, 1f to Color.Black.copy(alpha = .7f)),
                                        ),
                                    )
                                    Text(
                                        tile.app.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                        modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 9.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        CardRow("Inputs") {
                            items(INPUTS) { t -> TileCard(t.first, t.second, t.third) }
                        }
                    }
                    item {
                        CardRow("Scroll test") {
                            items((1..30).toList()) { i ->
                                val h = (i * 37) % 360f
                                SpikeCard(onClick = {}) {
                                    Box(
                                        Modifier.fillMaxSize().background(
                                            Brush.linearGradient(
                                                listOf(Color.hsl(h, .6f, .45f), Color.hsl((h + 40) % 360f, .6f, .28f)),
                                            ),
                                        ),
                                    )
                                    Text(
                                        "$i", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                LaunchedEffect(Unit) {
                    if (list.isNotEmpty()) runCatching { firstCard.requestFocus() }
                    withFrameNanos { }
                    withFrameNanos { }
                    onReady()
                }
            }
        }
    }
}

private val INPUTS = listOf(
    Triple("Laptop", "HDMI 1", listOf(Color(0xFF3A7BD5), Color(0xFF1E3C72))),
    Triple("PlayStation", "HDMI 3", listOf(Color(0xFF2B2F77), Color(0xFF141852))),
    Triple("Games", "Dijo Games", listOf(Color(0xFFF7971E), Color(0xFFD63A6A))),
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CardRow(title: String, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column {
        Text(
            title, color = Color.White.copy(alpha = .85f), fontSize = 15.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 48.dp, bottom = 9.dp),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().focusRestorer(),
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
private fun SpikeCard(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.size(width = 160.dp, height = 90.dp),
        shape = CardDefaults.shape(shape = CardShape),
        scale = CardDefaults.scale(focusedScale = 1.1f),
        border = CardDefaults.border(
            focusedBorder = Border(border = BorderStroke(2.5.dp, Color.White), shape = CardShape),
        ),
        colors = CardDefaults.colors(containerColor = Color(0xFF262A38)),
    ) {
        Box(Modifier.fillMaxSize()) { content() }
    }
}

@Composable
private fun TileCard(name: String, sub: String, colors: List<Color>) {
    SpikeCard(onClick = {}) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(sub, color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun Header() {
    val now by produceState(Date()) {
        while (true) {
            value = Date()
            delay(1000)
        }
    }
    val time = remember(now.time / 60_000) { SimpleDateFormat("h:mm", Locale.getDefault()).format(now) }
    val date = remember(now.time / 60_000) { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now) }
    Row(
        Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 26.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(time, color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Light)
            Text(date, color = Color.White.copy(alpha = .8f), fontSize = 15.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("❄", color = Color.White.copy(alpha = .9f), fontSize = 30.sp)
            Spacer(Modifier.size(10.dp))
            Column {
                Text("−3°C", color = Color.White, fontSize = 24.sp)
                Spacer(Modifier.height(3.dp))
                Text("Light snow", color = Color.White.copy(alpha = .75f), fontSize = 13.sp)
            }
        }
    }
}
