package com.card108.app.presentation.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.card108.app.data.local.UserPreferences
import com.card108.app.data.network.LanDiscoveryManager
import com.card108.app.data.session.LanHostGameSession
import com.card108.app.data.session.OfflineGameSession
import com.card108.app.data.session.RemoteGameSession
import com.card108.app.domain.repository.GameSessionRepository
import com.card108.app.domain.repository.SessionConnectionState
import com.card108.app.domain.repository.SessionMode
import com.card108.app.presentation.state.AppScreen
import com.card108.app.presentation.state.AppUiState
import com.card108.shared.model.*
import com.card108.shared.protocol.JoinMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = UserPreferences(application)
    private val lanDiscovery = LanDiscoveryManager(application)

    private val _uiState = MutableStateFlow(
        AppUiState(
            playerName = prefs.playerName,
            onlineServerUrl = prefs.onlineServerUrl
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var activeSession: GameSessionRepository? = null
    private var sessionJobs: MutableList<Job> = mutableListOf()

    init {
        viewModelScope.launch {
            lanDiscovery.discoveredRooms.collect { rooms ->
                _uiState.update { it.copy(discoveredLanRooms = rooms) }
            }
        }
    }

    fun updatePlayerName(name: String) {
        val clean = name.take(18)
        prefs.playerName = clean
        _uiState.update { it.copy(playerName = clean) }
    }

    fun updateOnlineServerUrl(url: String) {
        prefs.onlineServerUrl = url
        _uiState.update { it.copy(onlineServerUrl = url) }
    }

    fun updateOnlineRoomCodeInput(code: String) {
        val digits = code.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(onlineRoomCodeInput = digits) }
    }

    fun openOfflineSetup() = _uiState.update { it.copy(currentScreen = AppScreen.OFFLINE_SETUP) }

    fun openLanScreen() {
        lanDiscovery.startDiscovery()
        _uiState.update { it.copy(currentScreen = AppScreen.LAN, isLanScanning = true) }
    }

    fun refreshLanScan() {
        lanDiscovery.startDiscovery()
        _uiState.update { it.copy(isLanScanning = true) }
    }

    fun openOnlineScreen() = _uiState.update { it.copy(currentScreen = AppScreen.ONLINE) }

    fun openRules() = _uiState.update { it.copy(currentScreen = AppScreen.RULES) }

    fun setOfflineBotCount(count: Int) = _uiState.update { it.copy(offlineBotCount = count.coerceIn(1, 3)) }
    fun setOfflineDeckSize(size: DeckSize) = _uiState.update { it.copy(offlineDeckSize = size) }
    fun setOfflineKingOfSpades(enabled: Boolean) = _uiState.update { it.copy(offlineKingOfSpades = enabled) }

    fun startOfflineGame() {
        val st = _uiState.value
        val session = OfflineGameSession(
            playerName = st.playerName.ifBlank { "Игрок" },
            botCount = st.offlineBotCount,
            deckSize = st.offlineDeckSize,
            kingOfSpadesEnabled = st.offlineKingOfSpades
        )
        attachSession(session, AppScreen.GAME_TABLE)
    }

    fun hostLanGame() {
        lanDiscovery.stopDiscovery()
        _uiState.update { it.copy(isLanScanning = false) }
        val session = LanHostGameSession(
            hostName = _uiState.value.playerName.ifBlank { "Хост" },
            discoveryManager = lanDiscovery
        )
        attachSession(session, AppScreen.LOBBY)
    }

    fun joinLanRoom(hostIp: String, port: Int = LanDiscoveryManager.DEFAULT_WS_PORT) {
        lanDiscovery.stopDiscovery()
        _uiState.update { it.copy(isLanScanning = false) }
        val url = "ws://$hostIp:$port/ws"
        val session = RemoteGameSession(
            mode = SessionMode.LAN_CLIENT,
            serverUrl = url,
            playerName = _uiState.value.playerName.ifBlank { "Игрок" },
            sessionToken = prefs.sessionToken,
            joinMode = JoinMode.LAN
        )
        attachSession(session, AppScreen.LOBBY)
    }

    fun joinLanManualIp(rawAddress: String) {
        val cleaned = rawAddress.trim()
        if (cleaned.isBlank()) {
            showMessage("Введите IP-адрес хоста")
            return
        }
        val parts = cleaned.split(":")
        val ip = parts[0]
        val port = parts.getOrNull(1)?.toIntOrNull() ?: LanDiscoveryManager.DEFAULT_WS_PORT
        joinLanRoom(ip, port)
    }

    fun createOnlineRoom() {
        val url = validateOnlineUrl() ?: return
        val session = RemoteGameSession(
            mode = SessionMode.ONLINE,
            serverUrl = url,
            playerName = _uiState.value.playerName.ifBlank { "Игрок" },
            sessionToken = prefs.sessionToken,
            joinMode = JoinMode.CREATE_ROOM
        )
        attachSession(session, AppScreen.LOBBY)
    }

    fun joinOnlineRoomByCode() {
        val url = validateOnlineUrl() ?: return
        val code = _uiState.value.onlineRoomCodeInput.trim()
        if (code.length != 6) {
            showMessage("Введите 6-значный код комнаты")
            return
        }
        val session = RemoteGameSession(
            mode = SessionMode.ONLINE,
            serverUrl = url,
            playerName = _uiState.value.playerName.ifBlank { "Игрок" },
            sessionToken = prefs.sessionToken,
            joinMode = JoinMode.JOIN_ROOM,
            roomCode = code
        )
        attachSession(session, AppScreen.LOBBY)
    }

    fun joinOnlineMatchmaking() {
        val url = validateOnlineUrl() ?: return
        val session = RemoteGameSession(
            mode = SessionMode.ONLINE,
            serverUrl = url,
            playerName = _uiState.value.playerName.ifBlank { "Игрок" },
            sessionToken = prefs.sessionToken,
            joinMode = JoinMode.MATCHMAKING
        )
        attachSession(session, AppScreen.LOBBY)
    }

    private fun validateOnlineUrl(): String? {
        val raw = _uiState.value.onlineServerUrl.trim()
        if (raw.isBlank() || raw.contains("YOUR_VPS_IP")) {
            showMessage("Укажите адрес вашего VPS сервера (например, ws://1.2.3.4:8080/ws)")
            return null
        }
        val normalized = when {
            raw.startsWith("ws://") || raw.startsWith("wss://") -> raw
            raw.startsWith("http://") -> raw.replaceFirst("http://", "ws://")
            raw.startsWith("https://") -> raw.replaceFirst("https://", "wss://")
            else -> "ws://$raw"
        }
        return if (normalized.endsWith("/ws")) normalized else "${normalized.trimEnd('/')}/ws"
    }

    private fun attachSession(session: GameSessionRepository, initialScreen: AppScreen) {
        viewModelScope.launch {
            detachSession()
            activeSession = session
            _uiState.update {
                it.copy(
                    currentScreen = initialScreen,
                    connectionState = SessionConnectionState.Connecting,
                    gameView = null,
                    selectedCardIds = emptyList(),
                    activeEmojis = emptyMap()
                )
            }

            sessionJobs += viewModelScope.launch {
                session.connectionState.collect { st ->
                    _uiState.update { it.copy(connectionState = st) }
                }
            }
            sessionJobs += viewModelScope.launch {
                session.viewState.collect { view ->
                    if (view != null) {
                        val validIds = view.selfHand.map { it.id }.toSet()
                        val targetScreen = if (view.phase == GamePhase.LOBBY) {
                            AppScreen.LOBBY
                        } else {
                            AppScreen.GAME_TABLE
                        }
                        _uiState.update { cur ->
                            cur.copy(
                                currentScreen = if (cur.currentScreen == AppScreen.LOBBY || cur.currentScreen == AppScreen.GAME_TABLE) {
                                    targetScreen
                                } else cur.currentScreen,
                                gameView = view,
                                activeTimerSeconds = view.turnSecondsLeft,
                                selectedCardIds = if (view.currentTurnPlayerId != view.selfPlayerId) {
                                    emptyList()
                                } else {
                                    cur.selectedCardIds.filter { it in validIds }
                                }
                            )
                        }
                    }
                }
            }
            sessionJobs += viewModelScope.launch {
                session.timerTick.collect { tick ->
                    if (tick != null) {
                        _uiState.update { it.copy(activeTimerSeconds = tick.second) }
                    }
                }
            }
            sessionJobs += viewModelScope.launch {
                session.emojis.collect { event ->
                    _uiState.update { cur ->
                        cur.copy(activeEmojis = cur.activeEmojis + (event.playerId to event))
                    }
                    launch {
                        delay(2600L)
                        _uiState.update { cur ->
                            if (cur.activeEmojis[event.playerId]?.id == event.id) {
                                cur.copy(activeEmojis = cur.activeEmojis - event.playerId)
                            } else cur
                        }
                    }
                }
            }
            sessionJobs += viewModelScope.launch {
                session.errors.collect { msg ->
                    showMessage(msg)
                }
            }
        }
    }

    private suspend fun detachSession() {
        sessionJobs.forEach { it.cancel() }
        sessionJobs.clear()
        activeSession?.leaveAndClose()
        activeSession = null
    }

    // --- Lobby actions ---
    fun updateLobbySettings(deckSize: DeckSize, kingOfSpadesEnabled: Boolean) {
        viewModelScope.launch { activeSession?.updateSettings(deckSize, kingOfSpadesEnabled) }
    }

    fun addBot() {
        viewModelScope.launch { activeSession?.addBot() }
    }

    fun removePlayer(playerId: String) {
        viewModelScope.launch { activeSession?.removePlayer(playerId) }
    }

    fun startMatch() {
        viewModelScope.launch { activeSession?.startMatch() }
    }

    // --- Gameplay actions ---
    fun toggleCardSelection(card: Card) {
        val view = _uiState.value.gameView ?: return
        if (view.currentTurnPlayerId != view.selfPlayerId || view.awaitingSuitChoice) return

        val currentSelected = _uiState.value.selectedCardIds
        if (card.id in currentSelected) {
            _uiState.update { it.copy(selectedCardIds = currentSelected - card.id) }
            return
        }

        // If player just drew a card, only that card can be selected & played
        if (view.hasDrawnThisTurn && view.drawnCardId != null) {
            if (card.id == view.drawnCardId && card.id in view.playableCardIds) {
                _uiState.update { it.copy(selectedCardIds = listOf(card.id)) }
            } else {
                showMessage("Можно сбросить только взятую карту или нажать «Пас»")
            }
            return
        }

        if (currentSelected.isEmpty()) {
            if (card.id !in view.playableCardIds) {
                showMessage("Эта карта сейчас не подходит")
                return
            }
            _uiState.update { it.copy(selectedCardIds = listOf(card.id)) }
            return
        }

        // Already have cards selected: check multi-discard rules!
        val firstCard = view.selfHand.firstOrNull { it.id == currentSelected.first() } ?: return
        if (firstCard.isQueen || card.isQueen) {
            showMessage("Даму можно сбросить только по одной")
            if (card.id in view.playableCardIds) {
                _uiState.update { it.copy(selectedCardIds = listOf(card.id)) }
            }
            return
        }

        if (card.rank == firstCard.rank) {
            // Same rank -> allow adding to multi-discard sequence!
            _uiState.update { it.copy(selectedCardIds = currentSelected + card.id) }
        } else if (card.id in view.playableCardIds) {
            // Different rank that is itself playable -> switch selection cleanly
            _uiState.update { it.copy(selectedCardIds = listOf(card.id)) }
        } else {
            showMessage("Для мультисброса выберите карты одного достоинства")
        }
    }

    fun clearSelection() = _uiState.update { it.copy(selectedCardIds = emptyList()) }

    fun playSelectedCards() {
        val ids = _uiState.value.selectedCardIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            activeSession?.playCards(ids)
            _uiState.update { it.copy(selectedCardIds = emptyList()) }
        }
    }

    fun playDrawnCard() {
        val view = _uiState.value.gameView ?: return
        val drawnId = view.drawnCardId ?: return
        if (drawnId !in view.playableCardIds) return
        viewModelScope.launch {
            activeSession?.playCards(listOf(drawnId))
            _uiState.update { it.copy(selectedCardIds = emptyList()) }
        }
    }

    fun drawCard() {
        viewModelScope.launch {
            activeSession?.drawCard()
            _uiState.update { it.copy(selectedCardIds = emptyList()) }
        }
    }

    fun acceptPenalty() {
        viewModelScope.launch {
            activeSession?.acceptPenalty()
            _uiState.update { it.copy(selectedCardIds = emptyList()) }
        }
    }

    fun passTurn() {
        viewModelScope.launch {
            activeSession?.passTurn()
            _uiState.update { it.copy(selectedCardIds = emptyList()) }
        }
    }

    fun chooseSuit(suit: Suit) {
        viewModelScope.launch { activeSession?.chooseSuit(suit) }
    }

    fun sendEmoji(emoji: String) {
        viewModelScope.launch { activeSession?.sendEmoji(emoji) }
    }

    fun nextRound() {
        viewModelScope.launch { activeSession?.nextRound() }
    }

    fun leaveGameToMenu() {
        viewModelScope.launch {
            lanDiscovery.stopDiscovery()
            detachSession()
            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.MAIN_MENU,
                    isLanScanning = false,
                    gameView = null,
                    selectedCardIds = emptyList(),
                    activeEmojis = emptyMap()
                )
            }
        }
    }

    fun navigateBack() {
        when (_uiState.value.currentScreen) {
            AppScreen.MAIN_MENU -> Unit
            AppScreen.LAN -> {
                lanDiscovery.stopDiscovery()
                _uiState.update { it.copy(currentScreen = AppScreen.MAIN_MENU, isLanScanning = false) }
            }
            AppScreen.OFFLINE_SETUP, AppScreen.ONLINE, AppScreen.RULES -> {
                _uiState.update { it.copy(currentScreen = AppScreen.MAIN_MENU) }
            }
            AppScreen.LOBBY, AppScreen.GAME_TABLE -> leaveGameToMenu()
        }
    }

    fun showMessage(msg: String) = _uiState.update { it.copy(snackbarMessage = msg) }
    fun clearSnackbar() = _uiState.update { it.copy(snackbarMessage = null) }

    override fun onCleared() {
        super.onCleared()
        lanDiscovery.releaseAll()
        sessionJobs.forEach { it.cancel() }
        viewModelScope.launch { activeSession?.leaveAndClose() }
    }
}
