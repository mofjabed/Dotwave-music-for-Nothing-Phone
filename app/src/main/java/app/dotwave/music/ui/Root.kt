package app.dotwave.music.ui

import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.dotwave.music.R
import app.dotwave.music.ui.components.DwBackground
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.screens.DownloadsScreen
import app.dotwave.music.ui.screens.EqualizerScreen
import app.dotwave.music.ui.screens.ExploreScreen
import app.dotwave.music.ui.screens.HomeScreen
import app.dotwave.music.ui.screens.LibraryScreen
import app.dotwave.music.ui.screens.LyricsScreen
import app.dotwave.music.ui.screens.NowPlayingScreen
import app.dotwave.music.ui.screens.SearchScreen
import app.dotwave.music.ui.screens.SettingsScreen
import app.dotwave.music.ui.screens.SourcesScreen
import app.dotwave.music.ui.screens.WelcomeScreen
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwRedSoft
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

object Routes {
    const val WELCOME = "welcome"
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val DOWNLOADS = "downloads"
    const val PLAYER = "player"
    const val LYRICS = "lyrics"
    const val QUEUE = "queue"
    const val EQ = "eq"
    const val SETTINGS = "settings"
    const val SOURCES = "sources"
    const val PLAYLIST = "playlist/{id}"
    fun playlist(id: Long) = "playlist/$id"
}

private val tabs = listOf(
    Triple(Routes.HOME, "Home", R.drawable.ic_home),
    Triple(Routes.EXPLORE, "Explore", R.drawable.ic_explore),
    Triple(Routes.SEARCH, "Search", R.drawable.ic_search),
    Triple(Routes.LIBRARY, "Library", R.drawable.ic_library),
)

@Composable
fun DotwaveRoot(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    if (!settings.loaded) { Box(Modifier.fillMaxSize().background(LocalDw.current.bg)); return }
    val nav = rememberNavController()
    // Decide the first screen once, so finishing onboarding doesn't rebuild the graph.
    val start = remember { if (settings.onboarded) Routes.HOME else Routes.WELCOME }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val player by vm.playerUi.collectAsStateWithLifecycle()
    val showChrome = route in tabs.map { it.first } || route == Routes.DOWNLOADS || route == Routes.SETTINGS || route == Routes.SOURCES || route == Routes.PLAYLIST
    val menu = remember { app.dotwave.music.ui.components.TrackMenuState() }
    val toast by vm.toast.collectAsStateWithLifecycle()

    LaunchedEffect(settings.phoneMusic) { if (settings.phoneMusic) vm.refreshPhone() }
    // A link shared from another app: show Downloads with the result sheet on top.
    val shared by vm.sharedLink.collectAsStateWithLifecycle()
    LaunchedEffect(shared, route) {
        if (shared != null && route != null && route != Routes.WELCOME) {
            if (route != Routes.DOWNLOADS) nav.navigate(Routes.DOWNLOADS) { launchSingleTop = true }
            vm.sharedLinkHandled()
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(app.dotwave.music.ui.components.LocalTrackMenu provides menu) {
    DwBackground(glow = route != Routes.PLAYER) {
        NavHost(nav, startDestination = start, modifier = Modifier.fillMaxSize()) {
            composable(Routes.WELCOME) { WelcomeScreen(vm) { nav.navigate(Routes.HOME) { popUpTo(Routes.WELCOME) { inclusive = true } } } }
            composable(Routes.HOME) { HomeScreen(vm, nav) }
            composable(Routes.EXPLORE) { ExploreScreen(vm, nav) }
            composable(Routes.SEARCH) { SearchScreen(vm, nav) }
            composable(Routes.LIBRARY) { LibraryScreen(vm, nav) }
            composable(Routes.DOWNLOADS) { DownloadsScreen(vm, nav) }
            composable(Routes.PLAYER) { NowPlayingScreen(vm, nav) }
            composable(Routes.LYRICS) { LyricsScreen(vm, nav) }
            composable(Routes.QUEUE) { LyricsScreen(vm, nav, queue = true) }
            composable(Routes.EQ) { EqualizerScreen(vm, nav) }
            composable(Routes.SETTINGS) { SettingsScreen(vm, nav) }
            composable(Routes.SOURCES) { SourcesScreen(vm, nav) }
            composable(Routes.PLAYLIST) { e ->
                val id = e.arguments?.getString("id")?.toLongOrNull()
                if (id != null) app.dotwave.music.ui.screens.PlaylistScreen(vm, nav, id)
            }
        }
        AnimatedVisibility(
            visible = showChrome, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (player.track != null) MiniPlayer(vm, onOpen = { nav.navigate(Routes.PLAYER) })
                Spacer(Modifier.height(10.dp))
                NavBar(route, nav)
            }
        }
        // Short confirmations ("Added to Gym mode"), above the bottom bar.
        AnimatedVisibility(
            visible = toast != null, enter = fadeIn() + slideInVertically { it }, exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (showChrome) 170.dp else 40.dp),
        ) {
            var last by remember { androidx.compose.runtime.mutableStateOf("") }
            toast?.let { last = it }
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(LocalDw.current.activeBg).padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(DwRed)); Spacer(Modifier.width(10.dp))
                Text(last, style = DwType.body(13, FontWeight.Medium), color = LocalDw.current.activeFg, maxLines = 1)
            }
        }
    }
    app.dotwave.music.ui.screens.TrackMenuHost(vm, menu)
    app.dotwave.music.ui.screens.LinkSheet(vm, nav)
    }
}

/**
 * Bottom-bar navigation. Every tab sits directly on top of Home, so tapping a tab
 * from any screen (Settings, Downloads, Sources, …) clears what was opened on top.
 */
fun navigateToTab(nav: NavHostController, route: String) {
    if (route == Routes.HOME) {
        if (!nav.popBackStack(Routes.HOME, inclusive = false)) nav.navigate(Routes.HOME) { launchSingleTop = true }
        return
    }
    nav.navigate(route) {
        popUpTo(Routes.HOME) { inclusive = false }
        launchSingleTop = true
    }
}

/** Space the floating mini player + nav take at the bottom of scrolling screens. */
val BottomChromePadding = 190.dp

@Composable
private fun NavBar(route: String?, nav: NavHostController) {
    val c = LocalDw.current
    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier.glass(shape).background(c.navBg, shape).height(64.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEach { (r, label, icon) ->
            val active = route == r
            val go = { navigateToTab(nav, r) }
            if (active) {
                Row(
                    Modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(c.activeBg).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DwIcon(icon, c.activeFg, 20.dp, label)
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = DwType.body(13, FontWeight.SemiBold), color = c.activeFg)
                }
            } else {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Tab, onClickLabel = label) { go() }, contentAlignment = Alignment.Center) {
                    DwIcon(icon, c.sub, 20.dp, label)
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(vm: MainViewModel, onOpen: () -> Unit) {
    val c = LocalDw.current
    val p by vm.playerUi.collectAsStateWithLifecycle()
    val t = p.track ?: return
    val shape = RoundedCornerShape(22.dp)
    val hx = app.dotwave.music.ui.components.rememberHaptics()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val dragX = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    var dragY by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    // Swipe left/right to skip, up to open the player.
    val swipe = Modifier.pointerInput(Unit) {
        val far = 60.dp.toPx()
        detectDragGestures(
            onDragStart = { dragY = 0f },
            onDragEnd = {
                val dx = dragX.value
                when {
                    -dragY > far && -dragY > kotlin.math.abs(dx) -> onOpen()
                    dx < -far -> { hx.bump(); vm.player.next() }
                    dx > far -> { hx.bump(); vm.player.previous() }
                }
                scope.launch { dragX.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = .7f)) }
            },
            onDragCancel = { scope.launch { dragX.animateTo(0f) } },
        ) { change, d -> change.consume(); dragY += d.y; scope.launch { dragX.snapTo((dragX.value + d.x).coerceIn(-160f, 160f)) } }
    }
    Box(
        Modifier.padding(horizontal = 14.dp).fillMaxWidth()
            .graphicsLayer { translationX = dragX.value; alpha = 1f - kotlin.math.abs(dragX.value) / 400f }
            .then(swipe).glass(shape).background(c.navBg.copy(alpha = .55f), shape).clickable(onClick = onOpen),
    ) {
        Row(Modifier.height(64.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            app.dotwave.music.ui.components.Artwork(t, 44.dp, 14.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = DwType.body(14, FontWeight.Medium), color = c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.artist, style = DwType.body(12), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
            }
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { hx.tap(); vm.player.toggle() }, contentAlignment = Alignment.Center) {
                DwIcon(if (p.isPlaying) R.drawable.ic_pause else R.drawable.ic_play, c.fg, 18.dp, if (p.isPlaying) "Pause" else "Play")
            }
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { hx.tap(); vm.player.next() }, contentAlignment = Alignment.Center) {
                DwIcon(R.drawable.ic_next, c.fg, 16.dp, "Next")
            }
        }
        // thin progress line
        val frac = if (p.durationMs > 0) (p.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f) else 0f
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp).fillMaxWidth(frac).height(2.dp).background(Brush.horizontalGradient(listOf(DwRed, DwRedSoft))))
    }
}

@Suppress("unused")
private val unusedColor = Color.Transparent
