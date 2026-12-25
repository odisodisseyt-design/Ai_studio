package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppTab
import com.example.data.ConnectionState
import com.example.data.GenerationParams
import com.example.data.PixelLabMode
import com.example.data.PreviewBgMode
import com.example.data.PromptSuggestion
import com.example.data.ServerConnectionStatus
import com.example.data.ServerPresetType
import com.example.data.SpriteChatRepository
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.ServerProfileEntity
import com.example.data.local.SpriteEntity
import com.example.data.update.GitHubUpdater
import com.example.data.update.InstallCallbackEvent
import com.example.data.update.InstallEventBus
import com.example.data.update.ReleaseInfo
import com.example.data.update.UpdateState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed class UiEvent {
    data class Snackbar(val message: String) : UiEvent()
    data class Share(val intent: Intent) : UiEvent()
    data class OpenIntent(val intent: Intent) : UiEvent()
}

data class SpriteChatUiState(
    val activeTab: AppTab = AppTab.CHAT,
    val darkTheme: Boolean = true,
    val servers: List<ServerProfileEntity> = emptyList(),
    val activeServerId: Long? = null,
    val serverStatuses: Map<Long, ServerConnectionStatus> = emptyMap(),
    val sessions: List<ChatSessionEntity> = emptyList(),
    val activeSessionId: Long? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val sessionSpritesByMessage: Map<Long, List<SpriteEntity>> = emptyMap(),
    val allSprites: List<SpriteEntity> = emptyList(),
    val promptText: String = "",
    val params: GenerationParams = GenerationParams(),
    val paramsExpanded: Boolean = false,
    val isGenerating: Boolean = false,
    val referencePath: String? = null,
    val referenceBytes: ByteArray? = null,
    val inpaintMaskBytes: ByteArray? = null,
    val previewBgMode: PreviewBgMode = PreviewBgMode.CHECKER,
    val inspectedSprite: SpriteEntity? = null,
    val editingSprite: SpriteEntity? = null,
    val inspectedPalette: List<Int> = emptyList(),
    val galleryFilterPreset: ServerPresetType? = null,
    val galleryFilterSize: Int? = null,
    val updateState: UpdateState = UpdateState.Idle,
    val autoUpdateEnabled: Boolean = true,
    val lastUpdateCheckAt: Long = 0L,
    val canInstallPackages: Boolean = false,
    val updateBannerDismissed: Boolean = false,
    val currentVersionName: String = "1.0",
    val currentVersionCode: Int = 1,
) {
    val activeServer: ServerProfileEntity?
        get() = servers.find { it.id == activeServerId } ?: servers.firstOrNull()

    val activeServerStatus: ServerConnectionStatus
        get() = activeServer?.let { serverStatuses[it.id] } ?: ServerConnectionStatus()

    val activeSession: ChatSessionEntity?
        get() = sessions.find { it.id == activeSessionId } ?: sessions.firstOrNull()

    val filteredGallerySprites: List<SpriteEntity>
        get() = allSprites.filter { sprite ->
            val matchPreset = galleryFilterPreset == null || sprite.presetType == galleryFilterPreset.name
            val matchSize = galleryFilterSize == null || sprite.width == galleryFilterSize
            matchPreset && matchSize
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SpriteChatViewModel(
    private val repository: SpriteChatRepository,
    private val updater: GitHubUpdater,
) : ViewModel() {

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    private val _activeTab = MutableStateFlow(AppTab.CHAT)
    private val _serverStatuses = MutableStateFlow<Map<Long, ServerConnectionStatus>>(emptyMap())
    private val _promptText = MutableStateFlow("")
    private val _params = MutableStateFlow(GenerationParams())
    private val _paramsExpanded = MutableStateFlow(false)
    private val _isGenerating = MutableStateFlow(false)
    private val _reference = MutableStateFlow<Pair<String, ByteArray>?>(null)
    private val _inpaintMaskBytes = MutableStateFlow<ByteArray?>(null)
    private val _previewBgMode = MutableStateFlow(PreviewBgMode.CHECKER)
    private val _inspectedSprite = MutableStateFlow<SpriteEntity?>(null)
    private val _editingSprite = MutableStateFlow<SpriteEntity?>(null)
    private val _inspectedPalette = MutableStateFlow<List<Int>>(emptyList())
    private val _galleryFilterPreset = MutableStateFlow<ServerPresetType?>(null)
    private val _galleryFilterSize = MutableStateFlow<Int?>(null)
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private val _canInstallPackages = MutableStateFlow(updater.canRequestPackageInstalls())
    private val _updateBannerDismissed = MutableStateFlow(false)

    private val activeSessionIdFlow = combine(
        repository.activeSessionId,
        repository.sessions,
    ) { savedId, sessions ->
        sessions.find { it.id == savedId }?.id ?: sessions.firstOrNull()?.id
    }

    private val messagesFlow = activeSessionIdFlow.flatMapLatest { sid ->
        if (sid != null) repository.observeMessages(sid) else flowOf(emptyList())
    }

    private val sessionSpritesFlow = activeSessionIdFlow.flatMapLatest { sid ->
        if (sid != null) repository.observeSpritesBySession(sid) else flowOf(emptyList())
    }

    private val localUiPart1 = combine(
        _activeTab,
        _serverStatuses,
        _promptText,
        _params,
        _paramsExpanded,
    ) { tab, statuses, prompt, params, expanded ->
        LocalPart1(tab, statuses, prompt, params, expanded)
    }

    private val localUiPart2 = combine(
        _isGenerating,
        combine(_reference, _inpaintMaskBytes) { r, m -> r to m },
        _previewBgMode,
        combine(_inspectedSprite, _editingSprite) { i, e -> i to e },
        _inspectedPalette,
    ) { gen, refMask, bg, inspEdit, palette ->
        LocalPart2(gen, refMask.first, refMask.second, bg, inspEdit.first, inspEdit.second, palette)
    }

    private val galleryFiltersFlow = combine(
        _galleryFilterPreset,
        _galleryFilterSize,
    ) { preset, size -> preset to size }

    private val dataPart = combine(
        repository.darkTheme,
        repository.servers,
        repository.activeServerId,
        repository.sessions,
        activeSessionIdFlow,
    ) { dark, servers, activeSrvId, sessions, activeSesId ->
        DataPart(dark, servers, activeSrvId, sessions, activeSesId)
    }

    private val updateUiFlow = combine(
        _updateState,
        repository.autoUpdateEnabled,
        repository.lastUpdateCheckAt,
        _canInstallPackages,
        _updateBannerDismissed,
    ) { state, autoEnabled, lastCheck, canInstall, dismissed ->
        UpdatePart(state, autoEnabled, lastCheck, canInstall, dismissed)
    }

    val uiState: StateFlow<SpriteChatUiState> = combine(
        dataPart,
        messagesFlow,
        sessionSpritesFlow,
        repository.allSprites,
        combine(localUiPart1, localUiPart2, galleryFiltersFlow, updateUiFlow) { p1, p2, f, upd ->
            Quad(p1, p2, f, upd)
        },
    ) { data, messages, sessionSprites, allSprites, quad ->
        val (p1, p2, filters, upd) = quad
        SpriteChatUiState(
            activeTab = p1.tab,
            darkTheme = data.darkTheme,
            servers = data.servers,
            activeServerId = data.activeServerId ?: data.servers.firstOrNull()?.id,
            serverStatuses = p1.statuses,
            sessions = data.sessions,
            activeSessionId = data.activeSessionId,
            messages = messages,
            sessionSpritesByMessage = sessionSprites.groupBy { it.messageId },
            allSprites = allSprites,
            promptText = p1.prompt,
            params = p1.params,
            paramsExpanded = p1.expanded,
            isGenerating = p2.isGenerating,
            referencePath = p2.reference?.first,
            referenceBytes = p2.reference?.second,
            inpaintMaskBytes = p2.maskBytes,
            previewBgMode = p2.previewBgMode,
            inspectedSprite = p2.inspectedSprite,
            editingSprite = p2.editingSprite,
            inspectedPalette = p2.inspectedPalette,
            galleryFilterPreset = filters.first,
            galleryFilterSize = filters.second,
            updateState = upd.state,
            autoUpdateEnabled = upd.autoEnabled,
            lastUpdateCheckAt = upd.lastCheck,
            canInstallPackages = upd.canInstall,
            updateBannerDismissed = upd.dismissed,
            currentVersionName = updater.currentVersionName,
            currentVersionCode = updater.currentVersionCode,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SpriteChatUiState(
            currentVersionName = updater.currentVersionName,
            currentVersionCode = updater.currentVersionCode,
        ),
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            val autoUpdate = repository.autoUpdateEnabled.first()
            if (autoUpdate) {
                checkForUpdates(silent = true, autoDownloadIfSilent = true)
            }
        }
        viewModelScope.launch {
            InstallEventBus.events.collect { event ->
                when (event) {
                    InstallCallbackEvent.Success -> {
                        _updateState.value = UpdateState.UpToDate(updater.currentVersionName)
                        _events.emit(UiEvent.Snackbar("Обновление установлено"))
                    }
                    InstallCallbackEvent.PendingUserConfirmation -> {
                        _events.emit(UiEvent.Snackbar("Подтвердите установку в системном окне Android"))
                    }
                    is InstallCallbackEvent.Failed -> {
                        _updateState.value = UpdateState.Error(event.message, silent = false)
                        _events.emit(UiEvent.Snackbar(event.message))
                    }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun toggleTheme() {
        viewModelScope.launch {
            repository.setDarkTheme(!uiState.value.darkTheme)
        }
    }

    fun updatePrompt(text: String) {
        _promptText.value = text
    }

    fun applySuggestion(suggestion: PromptSuggestion) {
        _promptText.value = suggestion.prompt
        _params.update {
            it.copy(
                size = suggestion.size,
                steps = 25,
                guidanceScale = 6.0f,
                transparentBg = suggestion.transparent,
                mode = suggestion.mode,
                cameraView = suggestion.cameraView,
                animationAction = suggestion.animationAction,
                tilesetFormat = suggestion.tilesetFormat,
            )
        }
    }

    fun toggleParamsExpanded() {
        _paramsExpanded.update { !it }
    }

    fun updateParams(transform: (GenerationParams) -> GenerationParams) {
        _params.update(transform)
    }

    fun cyclePreviewBg() {
        _previewBgMode.update { cur ->
            val values = PreviewBgMode.entries
            values[(cur.ordinal + 1) % values.size]
        }
    }

    fun setPreviewBg(mode: PreviewBgMode) {
        _previewBgMode.value = mode
    }

    fun selectServer(serverId: Long) {
        viewModelScope.launch {
            repository.setActiveServerId(serverId)
            val srv = uiState.value.servers.find { it.id == serverId }
            if (srv != null) {
                _params.update { p ->
                    when (srv.presetEnum) {
                        ServerPresetType.SD15_REDMOND -> p.copy(
                            size = if (p.size < 256) 512 else p.size,
                            steps = 25,
                            guidanceScale = 6.0f,
                            loraWeight = 0.8f,
                            autoTriggerWords = true,
                            engine = srv.engine,
                        )
                        ServerPresetType.NGENSPRITE -> p.copy(
                            size = if (p.size > 128) 64 else p.size,
                            steps = 25,
                            guidanceScale = 5.0f,
                            engine = srv.engine,
                        )
                        ServerPresetType.CUSTOM -> p.copy(
                            engine = srv.engine,
                        )
                    }
                }
            }
        }
    }

    fun attachReference(uri: Uri) {
        viewModelScope.launch {
            val saved = repository.saveReferenceImage(uri)
            if (saved != null) {
                _reference.value = saved
                _events.emit(UiEvent.Snackbar("Референс прикреплён"))
            } else {
                _events.emit(UiEvent.Snackbar("Не удалось прочитать изображение"))
            }
        }
    }

    fun clearReference() {
        _reference.value = null
        _inpaintMaskBytes.value = null
    }

    fun editMessageIntoComposer(message: ChatMessageEntity) {
        _promptText.value = message.text
        _params.update {
            it.copy(
                size = if (message.width in listOf(16, 32, 64, 128, 256, 384, 512, 768)) message.width else it.size,
                steps = message.steps,
                guidanceScale = message.guidanceScale,
                seed = message.seed,
                transparentBg = message.transparentBg,
                engine = message.engine,
            )
        }
    }

    fun deleteMessage(message: ChatMessageEntity) {
        viewModelScope.launch {
            repository.deleteMessage(message.id)
            _events.emit(UiEvent.Snackbar("Сообщение удалено"))
        }
    }

    fun openEditor(sprite: SpriteEntity) {
        _editingSprite.value = sprite
    }

    fun closeEditor() {
        _editingSprite.value = null
    }

    fun saveEditedSprite(bitmap: android.graphics.Bitmap) {
        val target = _editingSprite.value ?: _inspectedSprite.value ?: return
        viewModelScope.launch {
            val saved = repository.saveEditedSprite(target, bitmap)
            _editingSprite.value = null
            _inspectedSprite.value = saved
            _inspectedPalette.value = repository.extractPalette(saved.filePath)
            _events.emit(UiEvent.Snackbar("Сохранена новая копия спрайта"))
        }
    }

    fun useInpaintMaskInChat(spritePath: String, maskBytes: ByteArray) {
        viewModelScope.launch {
            val refBytes = repository.readFileBytes(spritePath) ?: return@launch
            _reference.value = spritePath to refBytes
            _inpaintMaskBytes.value = maskBytes
            _params.update { it.copy(mode = PixelLabMode.INPAINT) }
            _editingSprite.value = null
            _inspectedSprite.value = null
            _activeTab.value = AppTab.CHAT
            _events.emit(UiEvent.Snackbar("Маска добавлена! Опишите, что перерисовать"))
        }
    }

    fun applyRemoveBackground(sprite: SpriteEntity) {
        viewModelScope.launch {
            val res = repository.removeBackground(sprite)
            if (res != null) {
                _inspectedSprite.value = res
                _inspectedPalette.value = repository.extractPalette(res.filePath)
                _events.emit(UiEvent.Snackbar("Фон удалён (сохранена копия RGBA)"))
            }
        }
    }

    fun applyOutline(sprite: SpriteEntity) {
        viewModelScope.launch {
            val res = repository.addOutline(sprite)
            if (res != null) {
                _inspectedSprite.value = res
                _inspectedPalette.value = repository.extractPalette(res.filePath)
                _events.emit(UiEvent.Snackbar("Добавлена обводка 1px"))
            }
        }
    }

    fun applyFlipHorizontal(sprite: SpriteEntity) {
        viewModelScope.launch {
            val res = repository.flipSpriteHorizontal(sprite)
            if (res != null) {
                _inspectedSprite.value = res
                _events.emit(UiEvent.Snackbar("Спрайт отражён по горизонтали"))
            }
        }
    }

    fun exportSpriteSheet(sprites: List<SpriteEntity>) {
        val first = sprites.firstOrNull() ?: return
        val factor = if (first.width <= 32) 4 else 2
        viewModelScope.launch {
            repository.exportSpriteSheet(sprites, factor)
                .onSuccess { name ->
                    _events.emit(UiEvent.Snackbar("Спрайтшит сохранён ($name)"))
                }
                .onFailure { e ->
                    _events.emit(UiEvent.Snackbar("Ошибка склейки: ${e.message}"))
                }
        }
    }

    fun sendPrompt(overridePrompt: String? = null, overrideSeed: Long? = null, useOverrideSeed: Boolean = false) {
        val state = uiState.value
        val prompt = (overridePrompt ?: state.promptText).trim()
        if (prompt.isEmpty() || state.isGenerating) return
        val server = state.activeServer ?: run {
            viewModelScope.launch { _events.emit(UiEvent.Snackbar("Сначала добавьте сервер ПК")) }
            _activeTab.value = AppTab.SERVERS
            return
        }

        val sessionId = state.activeSessionId
        val sendParams = if (useOverrideSeed) {
            state.params.copy(seed = overrideSeed)
        } else {
            state.params
        }
        val ref = _reference.value
        val mask = _inpaintMaskBytes.value

        if (overridePrompt == null) {
            _promptText.value = ""
        }
        _paramsExpanded.value = false
        _isGenerating.value = true

        viewModelScope.launch {
            val targetSession = sessionId ?: repository.createSession(serverId = server.id)
            val res = repository.sendPromptAndGenerate(
                sessionId = targetSession,
                server = server,
                rawPrompt = prompt,
                params = sendParams,
                referencePath = ref?.first,
                referenceBytes = ref?.second,
                maskBytes = mask,
            )
            _isGenerating.value = false
            res.onSuccess {
                _serverStatuses.update { map ->
                    map + (server.id to ServerConnectionStatus(
                        state = ConnectionState.ONLINE,
                        message = "Генерация успешна",
                        checkedAt = System.currentTimeMillis(),
                    ))
                }
            }.onFailure { err ->
                if (err.message?.contains("остановлена") != true) {
                    _serverStatuses.update { map ->
                        map + (server.id to ServerConnectionStatus(
                            state = ConnectionState.OFFLINE,
                            message = err.message,
                            checkedAt = System.currentTimeMillis(),
                        ))
                    }
                }
            }
        }
    }

    fun retryMessage(message: ChatMessageEntity) {
        val prompt = message.effectivePrompt.ifBlank { message.text }
        _params.update {
            it.copy(
                size = if (message.width in listOf(16, 32, 64, 128, 256, 384, 512, 768)) message.width else it.size,
                steps = message.steps,
                guidanceScale = message.guidanceScale,
                seed = message.seed,
                batchSize = message.batchSize,
                transparentBg = message.transparentBg,
                engine = message.engine,
            )
        }
        sendPrompt(overridePrompt = prompt, overrideSeed = message.seed, useOverrideSeed = true)
    }

    fun generateVariation(sprite: SpriteEntity) {
        val nextSeed = (sprite.seed ?: (System.currentTimeMillis() % 100000)) + 1L
        _params.update {
            it.copy(
                size = if (sprite.width in listOf(16, 32, 64, 128, 256, 384, 512, 768)) sprite.width else it.size,
                steps = sprite.steps,
                guidanceScale = sprite.guidanceScale,
                seed = nextSeed,
            )
        }
        _activeTab.value = AppTab.CHAT
        sendPrompt(overridePrompt = sprite.prompt, overrideSeed = nextSeed, useOverrideSeed = true)
    }

    fun cancelGeneration() {
        repository.cancelGeneration()
        _isGenerating.value = false
    }

    fun createNewChat() {
        viewModelScope.launch {
            repository.createSession(serverId = uiState.value.activeServerId)
            _activeTab.value = AppTab.CHAT
        }
    }

    fun selectSession(sessionId: Long) {
        viewModelScope.launch {
            repository.setActiveSessionId(sessionId)
            _activeTab.value = AppTab.CHAT
        }
    }

    fun renameSession(sessionId: Long, title: String) {
        viewModelScope.launch {
            repository.renameSession(sessionId, title)
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            val wasActive = uiState.value.activeSessionId == sessionId
            repository.deleteSession(sessionId)
            if (wasActive && uiState.value.sessions.size <= 1) {
                repository.createSession(serverId = uiState.value.activeServerId)
            }
        }
    }

    fun saveServer(server: ServerProfileEntity) {
        viewModelScope.launch {
            val id = repository.saveServer(server)
            if (uiState.value.activeServerId == null) {
                repository.setActiveServerId(id)
            }
            _events.emit(UiEvent.Snackbar("Сервер «${server.name}» сохранён"))
        }
    }

    fun deleteServer(server: ServerProfileEntity) {
        viewModelScope.launch {
            repository.deleteServer(server)
            _events.emit(UiEvent.Snackbar("Сервер удалён"))
        }
    }

    fun pingServer(server: ServerProfileEntity) {
        _serverStatuses.update {
            it + (server.id to ServerConnectionStatus(state = ConnectionState.CHECKING))
        }
        viewModelScope.launch {
            val status = repository.pingServer(server)
            _serverStatuses.update { it + (server.id to status) }
            val msg = if (status.state == ConnectionState.ONLINE) {
                "${server.name}: в сети (${status.latencyMs ?: 0} мс)"
            } else {
                "${server.name}: нет связи"
            }
            _events.emit(UiEvent.Snackbar(msg))
        }
    }

    fun openInspector(sprite: SpriteEntity) {
        _inspectedSprite.value = sprite
        _inspectedPalette.value = emptyList()
        viewModelScope.launch {
            _inspectedPalette.value = repository.extractPalette(sprite.filePath)
        }
    }

    fun closeInspector() {
        _inspectedSprite.value = null
        _inspectedPalette.value = emptyList()
    }

    fun reusePromptInChat(sprite: SpriteEntity) {
        _promptText.value = sprite.prompt
        _params.update {
            it.copy(
                size = if (sprite.width in listOf(16, 32, 64, 128, 256, 384, 512, 768)) sprite.width else it.size,
                steps = sprite.steps,
                guidanceScale = sprite.guidanceScale,
                seed = sprite.seed,
            )
        }
        closeInspector()
        _activeTab.value = AppTab.CHAT
    }

    fun exportSprite(sprite: SpriteEntity, upscaleFactor: Int) {
        viewModelScope.launch {
            repository.exportSpriteToGallery(sprite, upscaleFactor)
                .onSuccess { fileName ->
                    _events.emit(UiEvent.Snackbar("Сохранено в Pictures/SpriteChat ($fileName)"))
                }
                .onFailure { e ->
                    _events.emit(UiEvent.Snackbar("Ошибка сохранения: ${e.message}"))
                }
        }
    }

    fun shareSprite(sprite: SpriteEntity, upscaleFactor: Int) {
        viewModelScope.launch {
            repository.createShareIntent(sprite, upscaleFactor)
                .onSuccess { intent -> _events.emit(UiEvent.Share(intent)) }
                .onFailure { e -> _events.emit(UiEvent.Snackbar("Ошибка: ${e.message}")) }
        }
    }

    fun deleteSprite(sprite: SpriteEntity) {
        viewModelScope.launch {
            repository.deleteSprite(sprite)
            if (_inspectedSprite.value?.id == sprite.id) {
                closeInspector()
            }
            _events.emit(UiEvent.Snackbar("Спрайт удалён"))
        }
    }

    fun setGalleryPresetFilter(preset: ServerPresetType?) {
        _galleryFilterPreset.value = if (_galleryFilterPreset.value == preset) null else preset
    }

    fun setGallerySizeFilter(size: Int?) {
        _galleryFilterSize.value = if (_galleryFilterSize.value == size) null else size
    }

    fun showToast(message: String) {
        viewModelScope.launch { _events.emit(UiEvent.Snackbar(message)) }
    }

    fun refreshInstallPermission() {
        _canInstallPackages.value = updater.canRequestPackageInstalls()
    }

    fun toggleAutoUpdate(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoUpdateEnabled(enabled)
            _events.emit(
                UiEvent.Snackbar(
                    if (enabled) "Фоновые автообновления включены"
                    else "Фоновые автообновления выключены"
                )
            )
        }
    }

    fun dismissUpdateBanner() {
        _updateBannerDismissed.value = true
    }

    fun checkForUpdates(silent: Boolean = false, autoDownloadIfSilent: Boolean = false) {
        val current = _updateState.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading || current is UpdateState.Installing) {
            return
        }
        _updateState.value = UpdateState.Checking(silent = silent)
        viewModelScope.launch {
            val res = updater.checkForUpdate()
            repository.setLastUpdateCheckAt(System.currentTimeMillis())
            res.onSuccess { release ->
                when {
                    release == null -> {
                        _updateState.value = UpdateState.NoReleasesYet(updater.currentVersionName)
                        if (!silent) {
                            _events.emit(UiEvent.Snackbar("Релизы в ${GitHubUpdater.GITHUB_REPO} пока не опубликованы"))
                        }
                    }

                    updater.isNewerVersion(release.versionName) -> {
                        _updateBannerDismissed.value = false
                        _updateState.value = UpdateState.UpdateAvailable(release)
                        if (!silent) {
                            _events.emit(UiEvent.Snackbar("Найдено обновление ${release.tagName}"))
                        }
                        if (autoDownloadIfSilent && !release.apkDownloadUrl.isNullOrBlank()) {
                            downloadAndPrepareUpdate(release, autoInstall = true, silent = silent)
                        }
                    }

                    else -> {
                        _updateState.value = UpdateState.UpToDate(updater.currentVersionName)
                        if (!silent) {
                            _events.emit(UiEvent.Snackbar("У вас актуальная версия v${updater.currentVersionName}"))
                        }
                    }
                }
            }.onFailure { err ->
                val msg = err.message ?: "Не удалось проверить обновления на GitHub"
                _updateState.value = UpdateState.Error(msg, silent = silent)
                if (!silent) {
                    _events.emit(UiEvent.Snackbar(msg))
                }
            }
        }
    }

    fun downloadAndPrepareUpdate(
        release: ReleaseInfo? = null,
        autoInstall: Boolean = true,
        silent: Boolean = false,
    ) {
        val target = release ?: when (val s = _updateState.value) {
            is UpdateState.UpdateAvailable -> s.release
            else -> return
        }
        if (target.apkDownloadUrl.isNullOrBlank()) {
            openRepoUrl(target.htmlUrl)
            return
        }

        _updateState.value = UpdateState.Downloading(target, 0)
        viewModelScope.launch {
            val downloadRes = updater.downloadApk(target) { pct ->
                _updateState.value = UpdateState.Downloading(target, pct)
            }
            downloadRes.onSuccess { file ->
                _updateState.value = UpdateState.ReadyToInstall(target, file.absolutePath)
                if (autoInstall && updater.canRequestPackageInstalls()) {
                    installApkFile(target, file)
                } else if (!silent) {
                    _events.emit(UiEvent.Snackbar("Обновление ${target.tagName} скачано"))
                }
            }.onFailure { err ->
                val msg = err.message ?: "Ошибка загрузки обновления"
                _updateState.value = UpdateState.Error(msg, silent = silent)
                if (!silent) {
                    _events.emit(UiEvent.Snackbar(msg))
                }
            }
        }
    }

    fun installReadyUpdate() {
        val ready = _updateState.value as? UpdateState.ReadyToInstall ?: return
        if (!updater.canRequestPackageInstalls()) {
            requestInstallPermission()
            return
        }
        installApkFile(ready.release, File(ready.apkFilePath))
    }

    private fun installApkFile(release: ReleaseInfo, file: File) {
        _updateState.value = UpdateState.Installing(release)
        viewModelScope.launch {
            updater.installApk(file).onFailure { err ->
                val msg = err.message ?: "Не удалось запустить установку"
                _updateState.value = UpdateState.Error(msg, silent = false)
                _events.emit(UiEvent.Snackbar(msg))
            }
        }
    }

    fun requestInstallPermission() {
        viewModelScope.launch {
            _events.emit(UiEvent.OpenIntent(updater.openInstallPermissionSettings()))
        }
    }

    fun openRepoUrl(url: String) {
        val intent = updater.openReleasePage(url) ?: return
        viewModelScope.launch {
            _events.emit(UiEvent.OpenIntent(intent))
        }
    }

    private data class UpdatePart(
        val state: UpdateState,
        val autoEnabled: Boolean,
        val lastCheck: Long,
        val canInstall: Boolean,
        val dismissed: Boolean,
    )

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )

    private data class DataPart(
        val darkTheme: Boolean,
        val servers: List<ServerProfileEntity>,
        val activeServerId: Long?,
        val sessions: List<ChatSessionEntity>,
        val activeSessionId: Long?,
    )

    private data class LocalPart1(
        val tab: AppTab,
        val statuses: Map<Long, ServerConnectionStatus>,
        val prompt: String,
        val params: GenerationParams,
        val expanded: Boolean,
    )

    private data class LocalPart2(
        val isGenerating: Boolean,
        val reference: Pair<String, ByteArray>?,
        val maskBytes: ByteArray?,
        val previewBgMode: PreviewBgMode,
        val inspectedSprite: SpriteEntity?,
        val editingSprite: SpriteEntity?,
        val inspectedPalette: List<Int>,
    )

    companion object {
        fun factory(repository: SpriteChatRepository, updater: GitHubUpdater): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SpriteChatViewModel(repository, updater) as T
                }
            }
    }
}
