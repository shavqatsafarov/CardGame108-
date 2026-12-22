package com.card108.app.presentation.state

import com.card108.app.domain.repository.SessionConnectionState
import com.card108.shared.model.DeckSize
import com.card108.shared.model.EmojiEvent
import com.card108.shared.model.PlayerViewState
import com.card108.shared.protocol.LanRoomAnnouncement

enum class AppScreen {
    MAIN_MENU,
    OFFLINE_SETUP,
    LAN,
    ONLINE,
    LOBBY,
    GAME_TABLE,
    RULES
}

data class AppUiState(
    val currentScreen: AppScreen = AppScreen.MAIN_MENU,
    val playerName: String = "Игрок",
    val onlineServerUrl: String = "ws://YOUR_VPS_IP:8080/ws",
    val onlineRoomCodeInput: String = "",

    // Offline setup
    val offlineBotCount: Int = 3,
    val offlineDeckSize: DeckSize = DeckSize.DECK_36,
    val offlineKingOfSpades: Boolean = true,

    // LAN discovery
    val discoveredLanRooms: List<LanRoomAnnouncement> = emptyList(),
    val isLanScanning: Boolean = false,

    // Active session
    val connectionState: SessionConnectionState = SessionConnectionState.Disconnected,
    val gameView: PlayerViewState? = null,
    val selectedCardIds: List<String> = emptyList(),
    val activeTimerSeconds: Int = 30,
    val activeEmojis: Map<String, EmojiEvent> = emptyMap(),

    val snackbarMessage: String? = null
)
