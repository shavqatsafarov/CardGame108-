package com.card108.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.card108.app.presentation.screens.*
import com.card108.app.presentation.state.AppScreen
import com.card108.app.presentation.theme.Card108Theme
import com.card108.app.presentation.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Card108Theme {
                val vm: GameViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(uiState.snackbarMessage) {
                    val msg = uiState.snackbarMessage
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        vm.clearSnackbar()
                    }
                }

                BackHandler(enabled = uiState.currentScreen != AppScreen.MAIN_MENU) {
                    vm.navigateBack()
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { _ ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = uiState.currentScreen,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "screen_transition"
                        ) { screen ->
                            when (screen) {
                                AppScreen.MAIN_MENU -> MainMenuScreen(
                                    playerName = uiState.playerName,
                                    onPlayerNameChange = vm::updatePlayerName,
                                    onOfflineClick = vm::openOfflineSetup,
                                    onLanClick = vm::openLanScreen,
                                    onOnlineClick = vm::openOnlineScreen,
                                    onRulesClick = vm::openRules
                                )
                                AppScreen.OFFLINE_SETUP -> OfflineSetupScreen(
                                    botCount = uiState.offlineBotCount,
                                    deckSize = uiState.offlineDeckSize,
                                    kingOfSpadesEnabled = uiState.offlineKingOfSpades,
                                    onBotCountChange = vm::setOfflineBotCount,
                                    onDeckSizeChange = vm::setOfflineDeckSize,
                                    onKingOfSpadesChange = vm::setOfflineKingOfSpades,
                                    onStartGame = vm::startOfflineGame,
                                    onBack = vm::navigateBack
                                )
                                AppScreen.LAN -> LanScreen(
                                    rooms = uiState.discoveredLanRooms,
                                    isScanning = uiState.isLanScanning,
                                    onHostGame = vm::hostLanGame,
                                    onJoinRoom = { room -> vm.joinLanRoom(room.hostIp, room.port) },
                                    onJoinManualIp = vm::joinLanManualIp,
                                    onRefreshScan = vm::refreshLanScan,
                                    onBack = vm::navigateBack
                                )
                                AppScreen.ONLINE -> OnlineScreen(
                                    serverUrl = uiState.onlineServerUrl,
                                    roomCodeInput = uiState.onlineRoomCodeInput,
                                    onServerUrlChange = vm::updateOnlineServerUrl,
                                    onRoomCodeChange = vm::updateOnlineRoomCodeInput,
                                    onCreateRoom = vm::createOnlineRoom,
                                    onJoinByCode = vm::joinOnlineRoomByCode,
                                    onQuickMatch = vm::joinOnlineMatchmaking,
                                    onBack = vm::navigateBack
                                )
                                AppScreen.LOBBY -> LobbyScreen(
                                    view = uiState.gameView,
                                    connectionState = uiState.connectionState,
                                    onUpdateSettings = vm::updateLobbySettings,
                                    onAddBot = vm::addBot,
                                    onRemovePlayer = vm::removePlayer,
                                    onStartMatch = vm::startMatch,
                                    onLeave = vm::leaveGameToMenu
                                )
                                AppScreen.GAME_TABLE -> GameTableScreen(
                                    view = uiState.gameView,
                                    selectedCardIds = uiState.selectedCardIds,
                                    timerSecondsLeft = uiState.activeTimerSeconds,
                                    activeEmojis = uiState.activeEmojis,
                                    connectionState = uiState.connectionState,
                                    onCardTap = vm::toggleCardSelection,
                                    onPlaySelected = vm::playSelectedCards,
                                    onPlayDrawnCard = vm::playDrawnCard,
                                    onClearSelection = vm::clearSelection,
                                    onDrawCard = vm::drawCard,
                                    onAcceptPenalty = vm::acceptPenalty,
                                    onPassTurn = vm::passTurn,
                                    onChooseSuit = vm::chooseSuit,
                                    onSendEmoji = vm::sendEmoji,
                                    onNextRound = vm::nextRound,
                                    onPlayAgain = vm::startMatch,
                                    onExitToMenu = vm::leaveGameToMenu
                                )
                                AppScreen.RULES -> RulesScreen(
                                    onBack = vm::navigateBack
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
