package dev.shreyas.storageauditor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.data.SelectionBasket
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.permissions.AllFilesAccess
import dev.shreyas.storageauditor.ui.basket.BasketRoute
import dev.shreyas.storageauditor.ui.basket.BasketSummaryBar
import dev.shreyas.storageauditor.ui.browser.BrowserRoute
import dev.shreyas.storageauditor.ui.browser.BrowserTarget
import dev.shreyas.storageauditor.ui.dashboard.DashboardRoute
import dev.shreyas.storageauditor.ui.history.HistoryRoute
import dev.shreyas.storageauditor.ui.onboarding.OnboardingScreen
import dev.shreyas.storageauditor.ui.settings.SettingsRoute

private sealed interface DetailScreen {
    data class CategoryDetail(val category: Category) : DetailScreen
    data class FolderDetail(val path: String) : DetailScreen
    data object Basket : DetailScreen
    data object Settings : DetailScreen
}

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
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var stack by remember { mutableStateOf<List<DetailScreen>>(emptyList()) }
    val basket by SelectionBasket.items.collectAsStateWithLifecycle()

    BackHandler(enabled = stack.isNotEmpty() || tab != 0) {
        if (stack.isNotEmpty()) {
            stack = stack.dropLast(1)
        } else {
            tab = 0
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (stack.isEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    if (basket.isNotEmpty()) {
                        Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                            BasketSummaryBar(
                                count = basket.size,
                                bytes = basket.values.sumOf { it.alloc },
                                onReview = { stack = stack + DetailScreen.Basket },
                            )
                        }
                    }
                    TrunkBottomBar(
                        selected = tab,
                        onSelect = {
                            tab = it
                            stack = emptyList()
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            val top = stack.lastOrNull()
            when {
                top is DetailScreen.CategoryDetail -> BrowserRoute(
                    target = BrowserTarget.CategoryTarget(top.category),
                    onBack = { stack = stack.dropLast(1) },
                    onOpenFolder = { stack = stack + DetailScreen.FolderDetail(it) },
                    onOpenBasket = { stack = stack + DetailScreen.Basket },
                )
                top is DetailScreen.FolderDetail -> BrowserRoute(
                    target = BrowserTarget.FolderTarget(top.path),
                    onBack = { stack = stack.dropLast(1) },
                    onOpenFolder = { stack = stack + DetailScreen.FolderDetail(it) },
                    onOpenBasket = { stack = stack + DetailScreen.Basket },
                )
                top is DetailScreen.Basket -> BasketRoute(onBack = { stack = stack.dropLast(1) })
                top is DetailScreen.Settings -> SettingsRoute(onBack = { stack = stack.dropLast(1) })
                else -> when (tab) {
                    0 -> DashboardRoute(
                        onCategoryClick = { stack = stack + DetailScreen.CategoryDetail(it) },
                        onFolderClick = { stack = stack + DetailScreen.FolderDetail(it) },
                        onSettingsClick = { stack = stack + DetailScreen.Settings },
                    )
                    1 -> BrowserRoute(
                        target = BrowserTarget.AllFiles,
                        onOpenFolder = { stack = stack + DetailScreen.FolderDetail(it) },
                        onOpenBasket = { stack = stack + DetailScreen.Basket },
                    )
                    2 -> PlaceholderScreen(
                        title = "Clean",
                        body = "Duplicates, similar photos, WhatsApp cleanup, compression and archives are planned for the next releases. For now, open a category or Explore, tap files to add them to your basket, and move them to Trash.",
                    )
                    else -> HistoryRoute()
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
        shadowElevation = 10.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NAV_ITEMS.forEachIndexed { index, item ->
                val isSelected = index == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(if (isSelected) scheme.primaryContainer else Color.Transparent)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        )
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            painter = painterResource(item.icon),
                            contentDescription = null,
                            tint = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.label,
                            style = typography.labelSmall,
                            color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, body: String) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding().padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(title, style = typography.headlineMedium, color = scheme.onBackground)
        Spacer(Modifier.height(4.dp))
        Text("Trunk", style = typography.bodyMedium, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = scheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                body,
                style = typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
