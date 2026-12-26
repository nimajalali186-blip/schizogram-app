package com.schizogram.messenger.net

import com.schizogram.messenger.crypto.E2EECrypto
import com.schizogram.messenger.data.ChatMessage
import com.schizogram.messenger.data.MeshPeer
import com.schizogram.messenger.data.MessageType
import com.schizogram.messenger.data.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class OfflineMeshManager(
    private val scope: CoroutineScope,
    private val onPeerFound: (MeshPeer) -> Unit,
    private val onMeshMessage: (ChatMessage, MeshPeer) -> Unit
) {
    private val meshPort = 8767
    private var listenJob: Job? = null
    private var beaconJob: Job? = null

    fun start(profileProvider: () -> UserProfile) {
        stop()
        listenJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(meshPort)
                socket.broadcast = true
                socket.soTimeout = 2500
                val buf = ByteArray(16384)
                while (isActive) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        socket.receive(pkt)
                        val raw = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val obj = JSONObject(raw)
                        val myId = profileProvider().userId
                        val pid = obj.optString("peer_id")
                        if (pid.isBlank() || pid == myId) continue
                        val addr = pkt.address.hostAddress ?: ""
                        val peer = MeshPeer(
                            peerId = pid,
                            displayName = obj.optString("name", "کاربر آفلاین"),
                            emojiId = obj.optString("emoji_id", ""),
                            address = addr
                        )
                        onPeerFound(peer)
                        if (obj.optString("type") == "msg") {
                            val encText = obj.optString("text", "")
                            val plain = E2EECrypto.decrypt(encText, "schizo_mesh_room")
                            val msg = ChatMessage(
                                id = obj.optString("msg_id", "m_${System.currentTimeMillis()}"),
                                chatId = "mesh_$pid",
                                senderId = pid,
                                senderName = peer.displayName,
                                senderEmojiId = peer.emojiId,
                                type = MessageType.TEXT,
                                text = plain,
                                timestamp = obj.optLong("ts", System.currentTimeMillis()),
                                isOutgoing = false,
                                status = 2
                            )
                            onMeshMessage(msg, peer)
                        }
                    } catch (_: Exception) {
                        delay(300)
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { socket?.close() } catch (_: Exception) {}
            }
        }

        beaconJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    val p = profileProvider()
                    val hello = JSONObject().apply {
                        put("type", "hello")
                        put("peer_id", p.userId)
                        put("name", p.displayName)
                        put("emoji_id", p.statusEmojiId)
                    }.toString().toByteArray(Charsets.UTF_8)
                    DatagramSocket().use { s ->
                        s.broadcast = true
                        s.send(DatagramPacket(hello, hello.size, InetAddress.getByName("255.255.255.255"), meshPort))
                    }
                } catch (_: Exception) {}
                delay(4000)
            }
        }
    }

    fun sendMeshText(profile: UserProfile, msgId: String, plainText: String, targetIp: String = "255.255.255.255") {
        scope.launch(Dispatchers.IO) {
            try {
                val enc = E2EECrypto.encrypt(plainText, "schizo_mesh_room")
                val payload = JSONObject().apply {
                    put("type", "msg")
                    put("msg_id", msgId)
                    put("peer_id", profile.userId)
                    put("name", profile.displayName)
                    put("emoji_id", profile.statusEmojiId)
                    put("text", enc)
                    put("ts", System.currentTimeMillis())
                }.toString().toByteArray(Charsets.UTF_8)
                DatagramSocket().use { s ->
                    s.broadcast = true
                    val ip = if (targetIp.isBlank()) "255.255.255.255" else targetIp
                    s.send(DatagramPacket(payload, payload.size, InetAddress.getByName(ip), meshPort))
                }
            } catch (_: Exception) {}
        }
    }

    fun stop() {
        listenJob?.cancel()
        beaconJob?.cancel()
    }
}
