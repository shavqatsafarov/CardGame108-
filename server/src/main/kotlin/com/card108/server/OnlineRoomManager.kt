package com.card108.server

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

class OnlineRoomManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val rooms = ConcurrentHashMap<String, OnlineRoom>()
    private val matchmakingRoomCodes = mutableListOf<String>()
    private val matchLock = Any()

    fun createPrivateRoom(): OnlineRoom {
        val code = generateRoomCode()
        val room = OnlineRoom(code, scope) { removeRoom(it) }
        rooms[code] = room
        return room
    }

    fun getRoom(code: String): OnlineRoom? = rooms[code.trim()]

    fun findOrCreateMatchmakingRoom(): OnlineRoom {
        synchronized(matchLock) {
            matchmakingRoomCodes.removeAll { code ->
                val r = rooms[code]
                r == null || !r.isInLobbyWithSpace()
            }
            val existingCode = matchmakingRoomCodes.firstOrNull()
            if (existingCode != null) {
                rooms[existingCode]?.let { return it }
            }
            val room = createPrivateRoom()
            matchmakingRoomCodes.add(room.roomCode)
            return room
        }
    }

    fun removeRoom(code: String) {
        rooms.remove(code)
        synchronized(matchLock) {
            matchmakingRoomCodes.remove(code)
        }
    }

    fun activeRoomsCount(): Int = rooms.size

    private fun generateRoomCode(): String {
        repeat(100) {
            val code = Random.nextInt(100000, 999999).toString()
            if (!rooms.containsKey(code)) return code
        }
        return System.currentTimeMillis().toString().takeLast(6)
    }
}
