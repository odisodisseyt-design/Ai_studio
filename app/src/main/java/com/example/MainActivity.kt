package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.ui.SpriteChatViewModel
import com.example.ui.UiEvent
import com.example.ui.components.BridgeGuideSheet
import com.example.ui.components.ChatHistorySheet
import com.example.ui.components.SpriteInspectorDialog
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.ServersScreen
import com.example.ui.theme.SpriteChatTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as SpriteChatApp).container.repository
        setContent {
            val viewModel: SpriteChatViewModel = viewModel(
                factory = SpriteChatViewModel.factory(repository)
            )
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            SpriteChatTheme(darkTheme = state.darkTheme) {
                SpriteChatRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SpriteChatRoot(viewModel: SpriteChatViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showHistorySheet by remember { mutableStateOf(false) }
    var showGuideSheet by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.attachReference(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.Share -> {
                    runCatching {
                        context.startActivity(
                            android.content.Intent.createChooser(event.intent, "Поделиться спрайтом")
                        )
                    }
                }
            }
        }
    }

    if (state.activeTab != AppTab.CHAT && state.inspectedSprite == null) {
        BackHandler { viewModel.selectTab(AppTab.CHAT) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                        AppTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = stringResource(tabLabelRes(tab)),
                                    )
                                },
                                label = { Text(stringResource(tabLabelRes(tab))) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.statusBarsPadding()) {
                        AppTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = stringResource(tabLabelRes(tab)),
                                    )
                                },
                                label = { Text(stringResource(tabLabelRes(tab))) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (state.activeTab) {
                        AppTab.CHAT -> ChatScreen(
                            state = state,
                            onSelectServer = viewModel::selectServer,
                            onOpenHistory = { showHistorySheet = true },
                            onNewChat = viewModel::createNewChat,
                            onToggleTheme = viewModel::toggleTheme,
                            onCycleBgMode = viewModel::cyclePreviewBg,
                            onGoToServers = { viewModel.selectTab(AppTab.SERVERS) },
                            onPromptChange = viewModel::updatePrompt,
                            onApplySuggestion = viewModel::applySuggestion,
                            onToggleParams = viewModel::toggleParamsExpanded,
                            onParamsChange = viewModel::updateParams,
                            onPickReference = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClearReference = viewModel::clearReference,
                            onSend = { viewModel.sendPrompt() },
                            onCancel = viewModel::cancelGeneration,
                            onRetryMessage = viewModel::retryMessage,
                            onInspectSprite = viewModel::openInspector,
                            onVariation = viewModel::generateVariation,
                            onExportSprite = { sprite ->
                                val factor = if (sprite.width <= 32) 8 else 4
                                viewModel.exportSprite(sprite, factor)
                            },
                            onShareSprite = { sprite ->
                                val factor = if (sprite.width <= 32) 8 else 4
                                viewModel.shareSprite(sprite, factor)
                            },
                        )

                        AppTab.GALLERY -> GalleryScreen(
                            state = state,
                            onSelectPresetFilter = viewModel::setGalleryPresetFilter,
                            onSelectSizeFilter = viewModel::setGallerySizeFilter,
                            onCycleBg = viewModel::cyclePreviewBg,
                            onInspect = viewModel::openInspector,
                        )

                        AppTab.SERVERS -> ServersScreen(
                            state = state,
                            onSelectServer = viewModel::selectServer,
                            onPingServer = viewModel::pingServer,
                            onSaveServer = viewModel::saveServer,
                            onDeleteServer = viewModel::deleteServer,
                            onOpenGuide = { showGuideSheet = true },
                        )
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        ChatHistorySheet(
            sessions = state.sessions,
            activeSessionId = state.activeSessionId,
            onSelect = viewModel::selectSession,
            onCreateNew = viewModel::createNewChat,
            onDelete = viewModel::deleteSession,
            onDismiss = { showHistorySheet = false },
        )
    }

    if (showGuideSheet) {
        BridgeGuideSheet(
            onCopied = viewModel::showToast,
            onDismiss = { showGuideSheet = false },
        )
    }

    state.inspectedSprite?.let { sprite ->
        SpriteInspectorDialog(
            sprite = sprite,
            palette = state.inspectedPalette,
            darkTheme = state.darkTheme,
            initialBgMode = state.previewBgMode,
            onDismiss = viewModel::closeInspector,
            onExport = { factor -> viewModel.exportSprite(sprite, factor) },
            onShare = { factor -> viewModel.shareSprite(sprite, factor) },
            onReusePrompt = { viewModel.reusePromptInChat(sprite) },
            onVariation = {
                viewModel.closeInspector()
                viewModel.generateVariation(sprite)
            },
            onDelete = { viewModel.deleteSprite(sprite) },
            onCopiedMessage = viewModel::showToast,
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.CHAT -> if (selected) Icons.Rounded.Forum else Icons.Outlined.Forum
    AppTab.GALLERY -> if (selected) Icons.Rounded.Collections else Icons.Outlined.Collections
    AppTab.SERVERS -> if (selected) Icons.Rounded.Dns else Icons.Outlined.Dns
}

private fun tabLabelRes(tab: AppTab): Int = when (tab) {
    AppTab.CHAT -> R.string.nav_chat
    AppTab.GALLERY -> R.string.nav_gallery
    AppTab.SERVERS -> R.string.nav_servers
}
