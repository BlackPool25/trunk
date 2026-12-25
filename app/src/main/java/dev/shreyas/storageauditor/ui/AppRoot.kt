package dev.shreyas.storageauditor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.clean.SuggestionKind
import dev.shreyas.storageauditor.data.SelectionBasket
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.permissions.AllFilesAccess
import dev.shreyas.storageauditor.scan.IndexRefresher
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.ui.apps.AppCachesRoute
import dev.shreyas.storageauditor.ui.archives.ArchiveDetailRoute
import dev.shreyas.storageauditor.ui.archives.ArchivesRoute
import dev.shreyas.storageauditor.ui.basket.BasketRoute
import dev.shreyas.storageauditor.ui.basket.BasketSummaryBar
import dev.shreyas.storageauditor.ui.browser.BrowserRoute
import dev.shreyas.storageauditor.ui.browser.BrowserTarget
import dev.shreyas.storageauditor.ui.clean.CleanRoute
import dev.shreyas.storageauditor.ui.clean.CompressKind
import dev.shreyas.storageauditor.ui.clean.CompressSelectRoute
import dev.shreyas.storageauditor.ui.clean.BlurryRoute
import dev.shreyas.storageauditor.ui.clean.DuplicatesRoute
import dev.shreyas.storageauditor.ui.clean.PeriodArchiveRoute
import dev.shreyas.storageauditor.ui.clean.SimilarPhotosRoute
import dev.shreyas.storageauditor.ui.clean.SuggestionReviewRoute
import dev.shreyas.storageauditor.ui.clean.VideoCompressRoute
import dev.shreyas.storageauditor.ui.clean.WhatsAppRoute
import dev.shreyas.storageauditor.ui.dashboard.DashboardRoute
import dev.shreyas.storageauditor.ui.history.HistoryRoute
import dev.shreyas.storageauditor.ui.jobs.JobRoute
import dev.shreyas.storageauditor.ui.onboarding.OnboardingScreen
import dev.shreyas.storageauditor.ui.settings.SettingsRoute
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import dev.shreyas.storageauditor.ui.theme.groveBackground

private sealed interface DetailScreen {
    data class CategoryDetail(val category: Category) : DetailScreen
    data class FolderDetail(val path: String) : DetailScreen
    data object Basket : DetailScreen
    data object Settings : DetailScreen
    data class Suggestion(val kind: SuggestionKind) : DetailScreen
    data object Duplicates : DetailScreen
    data object SimilarPhotos : DetailScreen
    data object BlurryPhotos : DetailScreen
    data object WhatsApp : DetailScreen
    data object PeriodArchive : DetailScreen
    data class Job(val id: Long?) : DetailScreen
    data object CompressPhotos : DetailScreen
    data object CompressAudio : DetailScreen
    data object CompressVideos : DetailScreen
    data object Archives : DetailScreen
    data class ArchiveDetail(val zipPath: String) : DetailScreen
    data object AppCaches : DetailScreen
}

private data class TabKey(val tab: Int)

private data class NavItem(val label: String, val icon: Int)

private val NAV_ITEMS = listOf(
    NavItem("Home", R.drawable.ic_home),
    NavItem("Explore", R.drawable.ic_explore),
    NavItem("Clean", R.drawable.ic_clean),
    NavItem("History", R.drawable.ic_history),
)

@Composable
fun AppRoot() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(AllFilesAccess.isGranted(context)) }
    LifecycleResumeEffect(Unit) {
        granted = AllFilesAccess.isGranted(context)
        onPauseOrDispose { }
    }
    if (granted) {
        MainTabs()
    } else {
        OnboardingScreen(onGranted = { granted = true })
    }
}

@Composable
private fun MainTabs() {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var stack by remember { mutableStateOf<List<DetailScreen>>(emptyList()) }
    val basket by SelectionBasket.items.collectAsStateWithLifecycle()
    val scanning by ScanCoordinator.scanning.collectAsStateWithLifecycle()

    // Refresh the index quietly when Trunk comes to the foreground and the index is stale;
    // purge expired Trash items once per app start when auto-purge is on.
    LifecycleResumeEffect(Unit) {
        IndexRefresher.autoRefreshIfStale(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        IndexRefresher.purgeExpiredIfEnabled(context)
    }

    fun push(screen: DetailScreen) {
        stack = stack + screen
    }

    fun pop() {
        if (stack.isNotEmpty()) stack = stack.dropLast(1)
    }

    BackHandler(enabled = stack.isNotEmpty() || tab != 0) {
        if (stack.isNotEmpty()) {
            stack = stack.dropLast(1)
        } else {
            tab = 0
        }
    }

    Box(Modifier.fillMaxSize().groveBackground()) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (stack.isEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        // Explore shows its own basket dock (with Select all / Deselect shown) inside BrowserScreen.
                        visible = basket.isNotEmpty() && !(stack.isEmpty() && tab == 1),
                        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(tween(180)),
                        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(tween(140)),
                    ) {
                        Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                            BasketSummaryBar(
                                count = basket.size,
                                bytes = basket.values.sumOf { it.alloc },
                                onReview = { push(DetailScreen.Basket) },
                            )
                        }
                    }
                    TrunkBottomBar(
                        selected = tab,
                        onSelect = { selectedTab ->
                            if (selectedTab != tab) {
                                SoundFx.play(context, Sfx.SELECT)
                                tab = selectedTab
                                stack = emptyList()
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            val current: Any = stack.lastOrNull() ?: TabKey(tab)
            AnimatedContent(
                targetState = current,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                label = "screen",
            ) { key ->
                when (key) {
                    is DetailScreen.CategoryDetail -> BrowserRoute(
                        target = BrowserTarget.CategoryTarget(key.category),
                        onBack = { pop() },
                        onOpenFolder = { push(DetailScreen.FolderDetail(it)) },
                        onOpenBasket = { push(DetailScreen.Basket) },
                    )
                    is DetailScreen.FolderDetail -> BrowserRoute(
                        target = BrowserTarget.FolderTarget(key.path),
                        onBack = { pop() },
                        onOpenFolder = { push(DetailScreen.FolderDetail(it)) },
                        onOpenBasket = { push(DetailScreen.Basket) },
                    )
                    DetailScreen.Basket -> BasketRoute(onBack = { pop() })
                    DetailScreen.Settings -> SettingsRoute(onBack = { pop() })
                    is DetailScreen.Suggestion -> SuggestionReviewRoute(kind = key.kind, onBack = { pop() })
                    DetailScreen.Duplicates -> DuplicatesRoute(onBack = { pop() })
                    DetailScreen.SimilarPhotos -> SimilarPhotosRoute(onBack = { pop() })
                    DetailScreen.BlurryPhotos -> BlurryRoute(onBack = { pop() })
                    DetailScreen.WhatsApp -> WhatsAppRoute(onBack = { pop() })
                    DetailScreen.PeriodArchive -> PeriodArchiveRoute(
                        onBack = { pop() },
                        onOpenSettings = { push(DetailScreen.Settings) },
                        onOpenJob = { push(DetailScreen.Job(null)) },
                    )
                    is DetailScreen.Job -> JobRoute(jobId = key.id, onDone = { pop() })
                    DetailScreen.CompressPhotos -> CompressSelectRoute(
                        kind = CompressKind.PHOTOS,
                        onBack = { pop() },
                        onOpenSettings = { push(DetailScreen.Settings) },
                        onOpenJob = { push(DetailScreen.Job(null)) },
                    )
                    DetailScreen.CompressAudio -> CompressSelectRoute(
                        kind = CompressKind.AUDIO,
                        onBack = { pop() },
                        onOpenSettings = { push(DetailScreen.Settings) },
                        onOpenJob = { push(DetailScreen.Job(null)) },
                    )
                    DetailScreen.CompressVideos -> VideoCompressRoute(
                        onBack = { pop() },
                        onOpenSettings = { push(DetailScreen.Settings) },
                        onOpenJob = { push(DetailScreen.Job(null)) },
                    )
                    DetailScreen.Archives -> ArchivesRoute(
                        onBack = { pop() },
                        onOpenArchive = { push(DetailScreen.ArchiveDetail(it)) },
                    )
                    is DetailScreen.ArchiveDetail -> ArchiveDetailRoute(
                        zipPath = key.zipPath,
                        onBack = { pop() },
                        onOpenSettings = { push(DetailScreen.Settings) },
                    )
                    DetailScreen.AppCaches -> AppCachesRoute(onBack = { pop() })
                    is TabKey -> when (key.tab) {
                        0 -> DashboardRoute(
                            onCategoryClick = { push(DetailScreen.CategoryDetail(it)) },
                            onFolderClick = { push(DetailScreen.FolderDetail(it)) },
                            onSettingsClick = { push(DetailScreen.Settings) },
                            onOpenClean = { tab = 2 },
                        )
                        1 -> BrowserRoute(
                            target = BrowserTarget.AllFiles,
                            onOpenFolder = { push(DetailScreen.FolderDetail(it)) },
                            onOpenBasket = { push(DetailScreen.Basket) },
                        )
                        2 -> CleanRoute(
                            onOpenSuggestion = { push(DetailScreen.Suggestion(it)) },
                            onOpenDuplicates = { push(DetailScreen.Duplicates) },
                            onOpenSimilar = { push(DetailScreen.SimilarPhotos) },
                            onOpenBlurry = { push(DetailScreen.BlurryPhotos) },
                            onOpenWhatsApp = { push(DetailScreen.WhatsApp) },
                            onOpenPeriodArchive = { push(DetailScreen.PeriodArchive) },
                            onOpenArchives = { push(DetailScreen.Archives) },
                            onOpenCompressPhotos = { push(DetailScreen.CompressPhotos) },
                            onOpenCompressAudio = { push(DetailScreen.CompressAudio) },
                            onOpenCompressVideos = { push(DetailScreen.CompressVideos) },
                            onOpenAppCaches = { push(DetailScreen.AppCaches) },
                            onOpenJob = { push(DetailScreen.Job(null)) },
                        )
                        else -> HistoryRoute(
                            onOpenArchives = { push(DetailScreen.Archives) },
                            onOpenArchive = { push(DetailScreen.ArchiveDetail(it)) },
                            onOpenJob = { id -> push(DetailScreen.Job(id)) },
                        )
                    }
                    else -> Unit
                }
            }
            if (scanning && !(stack.isEmpty() && tab == 0)) {
                LinearProgressIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
    }
    }
}

@Composable
private fun TrunkBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(32.dp),
        color = scheme.surface,
        shadowElevation = 14.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NAV_ITEMS.forEachIndexed { index, item ->
                val isSelected = index == selected
                val background by animateColorAsState(
                    targetValue = if (isSelected) scheme.primary else Color.Transparent,
                    animationSpec = tween(220),
                    label = "tabBackground",
                )
                val tint by animateColorAsState(
                    targetValue = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "tabTint",
                )
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0.92f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                    label = "tabScale",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(background)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        )
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        },
                    ) {
                        Icon(
                            painter = painterResource(item.icon),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.label,
                            style = typography.labelSmall,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
