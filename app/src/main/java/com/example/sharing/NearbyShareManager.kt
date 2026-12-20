package com.example.sharing

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import com.example.database.TransferHistoryDao
import com.example.database.TransferHistoryEntity
import com.example.models.ActiveTransfer
import com.example.models.NearbyDevice
import com.example.models.NearbyRole
import com.example.storage.StorageEngine
import com.example.utils.FileUtils
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class IncomingFileMeta(
    val filePayloadId: Long,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val mimeType: String
)

data class NearbyUiState(
    val role: NearbyRole = NearbyRole.IDLE,
    val isPlayServicesAvailable: Boolean = true,
    val statusMessage: String = "Ready for offline peer-to-peer transfer",
    val errorMessage: String? = null,
    val discoveredDevices: List<NearbyDevice> = emptyList(),
    val pendingConnection: NearbyDevice? = null,
    val connectedDevice: NearbyDevice? = null,
    val activeTransfers: List<ActiveTransfer> = emptyList(),
    val selectedSendPaths: List<String> = emptyList()
)

class NearbyShareManager(
    private val context: Context,
    private val storageEngine: StorageEngine,
    private val historyDao: TransferHistoryDao
) {
    companion object {
        private const val SERVICE_ID = "com.aistudio.nexfileo.syxmtq.nearby"
        private val STRATEGY = Strategy.P2P_STAR
        private const val MAX_META_BYTES = 8 * 1024
        private const val MAX_SINGLE_FILE_BYTES = 20L * 1024L * 1024L * 1024L // 20 GB safety cap
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionsClient: ConnectionsClient by lazy { Nearby.getConnectionsClient(context) }

    private val _state = MutableStateFlow(
        NearbyUiState(isPlayServicesAvailable = checkPlayServices())
    )
    val state: StateFlow<NearbyUiState> = _state.asStateFlow()

    private val incomingMetaByPayloadId = mutableMapOf<Long, IncomingFileMeta>()
    private val incomingFilePayloads = mutableMapOf<Long, Payload>()
    private val outgoingFilesByPayloadId = mutableMapOf<Long, File>()
    private val transferStartTimes = mutableMapOf<Long, Long>()

    fun requiredPermissions(): Array<String> {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.NEARBY_WIFI_DEVICES
            perms += Manifest.permission.BLUETOOTH_SCAN
            perms += Manifest.permission.BLUETOOTH_ADVERTISE
            perms += Manifest.permission.BLUETOOTH_CONNECT
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms += Manifest.permission.BLUETOOTH_SCAN
            perms += Manifest.permission.BLUETOOTH_ADVERTISE
            perms += Manifest.permission.BLUETOOTH_CONNECT
            perms += Manifest.permission.ACCESS_COARSE_LOCATION
        } else {
            perms += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        return perms.toTypedArray()
    }

    fun hasRequiredPermissions(): Boolean = requiredPermissions().all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun checkPlayServices(): Boolean = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    fun setSelectedSendPaths(paths: List<String>) {
        _state.update { it.copy(selectedSendPaths = paths) }
    }

    fun addSendPaths(paths: List<String>) {
        _state.update { it.copy(selectedSendPaths = (it.selectedSendPaths + paths).distinct()) }
    }

    fun removeSendPath(path: String) {
        _state.update { it.copy(selectedSendPaths = it.selectedSendPaths - path) }
    }

    fun startAdvertising(deviceName: String) {
        if (!checkPlayServices()) {
            _state.update {
                it.copy(
                    isPlayServicesAvailable = false,
                    errorMessage = "Google Play Services is unavailable on this device. Nearby Connections requires Play Services."
                )
            }
            return
        }
        if (!hasRequiredPermissions()) {
            _state.update { it.copy(errorMessage = "Grant Nearby / Bluetooth permissions to receive files.") }
            return
        }
        stopAll()
        val options = AdvertisingOptions.Builder().setStrategy(STRATEGY).build()
        _state.update {
            it.copy(
                role = NearbyRole.ADVERTISING,
                statusMessage = "Waiting for nearby sender as \"$deviceName\"…",
                errorMessage = null
            )
        }
        connectionsClient.startAdvertising(deviceName, SERVICE_ID, connectionCallback, options)
            .addOnFailureListener { e ->
                _state.update {
                    it.copy(
                        role = NearbyRole.IDLE,
                        errorMessage = "Could not start advertising: ${e.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
    }

    fun startDiscovery() {
        if (!checkPlayServices()) {
            _state.update {
                it.copy(
                    isPlayServicesAvailable = false,
                    errorMessage = "Google Play Services is unavailable on this device. Nearby Connections requires Play Services."
                )
            }
            return
        }
        if (!hasRequiredPermissions()) {
            _state.update { it.copy(errorMessage = "Grant Nearby / Bluetooth permissions to discover receivers.") }
            return
        }
        stopAll()
        val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
        _state.update {
            it.copy(
                role = NearbyRole.DISCOVERING,
                discoveredDevices = emptyList(),
                statusMessage = "Scanning for nearby NexFileO receivers…",
                errorMessage = null
            )
        }
        connectionsClient.startDiscovery(SERVICE_ID, discoveryCallback, options)
            .addOnFailureListener { e ->
                _state.update {
                    it.copy(
                        role = NearbyRole.IDLE,
                        errorMessage = "Could not start discovery: ${e.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
    }

    fun requestConnection(endpointId: String, localName: String) {
        _state.update { it.copy(role = NearbyRole.CONNECTING, statusMessage = "Requesting connection…", errorMessage = null) }
        connectionsClient.requestConnection(localName, endpointId, connectionCallback)
            .addOnFailureListener { e ->
                _state.update {
                    it.copy(
                        role = NearbyRole.DISCOVERING,
                        errorMessage = "Connection request failed: ${e.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
    }

    fun acceptConnection(endpointId: String) {
        connectionsClient.acceptConnection(endpointId, payloadCallback)
            .addOnFailureListener { e ->
                _state.update { it.copy(errorMessage = "Failed accepting connection: ${e.localizedMessage}") }
            }
    }

    fun rejectConnection(endpointId: String) {
        connectionsClient.rejectConnection(endpointId)
        _state.update {
            it.copy(
                pendingConnection = null,
                role = if (it.connectedDevice != null) NearbyRole.CONNECTED else NearbyRole.IDLE,
                statusMessage = "Connection rejected"
            )
        }
    }

    fun sendSelectedFiles() {
        val peer = _state.value.connectedDevice ?: run {
            _state.update { it.copy(errorMessage = "Connect to a receiver device first.") }
            return
        }
        val paths = _state.value.selectedSendPaths
        if (paths.isEmpty()) {
            _state.update { it.copy(errorMessage = "Select at least one file to send.") }
            return
        }
        scope.launch {
            _state.update { it.copy(role = NearbyRole.TRANSFERRING, statusMessage = "Sending ${paths.size} file(s)…") }
            for (path in paths) {
                val file = File(path)
                if (!file.exists() || !file.isFile) continue
                try {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val filePayload = Payload.fromFile(pfd)
                    val sha = FileUtils.computeSha256(file).orEmpty()
                    val safeName = FileUtils.sanitizeFileName(file.name)
                    val metaJson = JSONObject().apply {
                        put("type", "FILE_META")
                        put("payloadId", filePayload.id)
                        put("fileName", safeName)
                        put("sizeBytes", file.length())
                        put("sha256", sha)
                        put("mimeType", FileUtils.detectMimeType(safeName))
                    }.toString()

                    outgoingFilesByPayloadId[filePayload.id] = file
                    transferStartTimes[filePayload.id] = System.currentTimeMillis()
                    upsertTransfer(
                        ActiveTransfer(
                            id = filePayload.id.toString(),
                            fileName = safeName,
                            direction = "SEND",
                            peerName = peer.name,
                            bytesTransferred = 0L,
                            totalBytes = file.length(),
                            speedBytesPerSec = 0L,
                            status = "ACTIVE"
                        )
                    )
                    connectionsClient.sendPayload(peer.endpointId, Payload.fromBytes(metaJson.toByteArray(Charsets.UTF_8)))
                    connectionsClient.sendPayload(peer.endpointId, filePayload)
                } catch (e: Exception) {
                    _state.update { it.copy(errorMessage = "Failed sending ${file.name}: ${e.localizedMessage}") }
                }
            }
        }
    }

    fun cancelTransfer(transferId: String) {
        val payloadId = transferId.toLongOrNull() ?: return
        connectionsClient.cancelPayload(payloadId)
        _state.update { st ->
            st.copy(
                activeTransfers = st.activeTransfers.map {
                    if (it.id == transferId) it.copy(status = "CANCELLED") else it
                }
            )
        }
    }

    fun retryTransfer(transfer: ActiveTransfer) {
        if (transfer.direction == "SEND") {
            val file = outgoingFilesByPayloadId[transfer.id.toLongOrNull()]
            if (file != null && file.exists()) {
                _state.update { it.copy(selectedSendPaths = listOf(file.absolutePath)) }
                sendSelectedFiles()
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun stopAll() {
        runCatching {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
            connectionsClient.stopAllEndpoints()
        }
        incomingMetaByPayloadId.clear()
        incomingFilePayloads.clear()
        outgoingFilesByPayloadId.clear()
        transferStartTimes.clear()
        _state.update {
            it.copy(
                role = NearbyRole.IDLE,
                pendingConnection = null,
                connectedDevice = null,
                discoveredDevices = emptyList(),
                statusMessage = "Idle"
            )
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val device = NearbyDevice(endpointId = endpointId, name = info.endpointName.take(40))
            _state.update { st ->
                val list = (st.discoveredDevices.filterNot { it.endpointId == endpointId } + device)
                st.copy(discoveredDevices = list, statusMessage = "Found ${list.size} nearby device(s)")
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _state.update { st ->
                st.copy(discoveredDevices = st.discoveredDevices.filterNot { it.endpointId == endpointId })
            }
        }
    }

    private val connectionCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            val pending = NearbyDevice(
                endpointId = endpointId,
                name = info.endpointName.take(40),
                authenticationToken = info.authenticationDigits,
                isIncomingConnection = info.isIncomingConnection
            )
            _state.update {
                it.copy(
                    role = NearbyRole.CONNECTING,
                    pendingConnection = pending,
                    statusMessage = "Verify pairing code ${info.authenticationDigits} with ${pending.name}"
                )
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    val peer = _state.value.pendingConnection?.copy(isConnected = true)
                        ?: NearbyDevice(endpointId = endpointId, name = "Connected Device", isConnected = true)
                    connectionsClient.stopAdvertising()
                    connectionsClient.stopDiscovery()
                    _state.update {
                        it.copy(
                            role = NearbyRole.CONNECTED,
                            pendingConnection = null,
                            connectedDevice = peer,
                            statusMessage = "Securely connected to ${peer.name}"
                        )
                    }
                }
                ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED -> {
                    _state.update {
                        it.copy(
                            role = NearbyRole.IDLE,
                            pendingConnection = null,
                            statusMessage = "Connection declined by peer"
                        )
                    }
                }
                else -> {
                    _state.update {
                        it.copy(
                            role = NearbyRole.IDLE,
                            pendingConnection = null,
                            errorMessage = "Connection failed (code ${result.status.statusCode})"
                        )
                    }
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            _state.update {
                it.copy(
                    role = NearbyRole.IDLE,
                    pendingConnection = null,
                    connectedDevice = null,
                    statusMessage = "Disconnected from peer"
                )
            }
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val bytes = payload.asBytes() ?: return
                    if (bytes.size > MAX_META_BYTES) return
                    runCatching {
                        val json = JSONObject(String(bytes, Charsets.UTF_8))
                        if (json.optString("type") == "FILE_META") {
                            val filePayloadId = json.getLong("payloadId")
                            val rawName = json.optString("fileName", "received_${System.currentTimeMillis()}")
                            val safeName = FileUtils.sanitizeFileName(rawName)
                            val size = json.optLong("sizeBytes", -1L)
                            if (size < 0L || size > MAX_SINGLE_FILE_BYTES) return@runCatching
                            val sha = json.optString("sha256", "")
                            val mime = json.optString("mimeType", FileUtils.detectMimeType(safeName))
                            val meta = IncomingFileMeta(filePayloadId, safeName, size, sha, mime)
                            incomingMetaByPayloadId[filePayloadId] = meta
                            transferStartTimes[filePayloadId] = System.currentTimeMillis()
                            upsertTransfer(
                                ActiveTransfer(
                                    id = filePayloadId.toString(),
                                    fileName = safeName,
                                    direction = "RECEIVE",
                                    peerName = _state.value.connectedDevice?.name ?: "Sender",
                                    bytesTransferred = 0L,
                                    totalBytes = size,
                                    speedBytesPerSec = 0L,
                                    status = "PENDING"
                                )
                            )
                            maybeFinalizeReceived(filePayloadId)
                        }
                    }
                }
                Payload.Type.FILE -> {
                    incomingFilePayloads[payload.id] = payload
                    transferStartTimes.putIfAbsent(payload.id, System.currentTimeMillis())
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            val id = update.payloadId
            val startedAt = transferStartTimes[id] ?: System.currentTimeMillis()
            val elapsedSec = ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.25)
            val speed = (update.bytesTransferred / elapsedSec).toLong()

            val status = when (update.status) {
                PayloadTransferUpdate.Status.IN_PROGRESS -> "ACTIVE"
                PayloadTransferUpdate.Status.SUCCESS -> "COMPLETED"
                PayloadTransferUpdate.Status.CANCELED -> "CANCELLED"
                PayloadTransferUpdate.Status.FAILURE -> "FAILED"
                else -> "PENDING"
            }

            _state.update { st ->
                val updated = st.activeTransfers.map { t ->
                    if (t.id == id.toString()) {
                        t.copy(
                            bytesTransferred = update.bytesTransferred,
                            totalBytes = if (update.totalBytes > 0L) update.totalBytes else t.totalBytes,
                            speedBytesPerSec = speed,
                            status = status
                        )
                    } else t
                }
                st.copy(activeTransfers = updated)
            }

            if (update.status == PayloadTransferUpdate.Status.SUCCESS) {
                val outFile = outgoingFilesByPayloadId[id]
                if (outFile != null) {
                    scope.launch {
                        historyDao.insert(
                            TransferHistoryEntity(
                                fileName = outFile.name,
                                filePath = outFile.absolutePath,
                                sizeBytes = outFile.length(),
                                direction = "SENT",
                                peerName = _state.value.connectedDevice?.name ?: "Receiver",
                                status = "COMPLETED",
                                sha256 = FileUtils.computeSha256(outFile)
                            )
                        )
                    }
                } else {
                    maybeFinalizeReceived(id)
                }
            } else if (update.status == PayloadTransferUpdate.Status.FAILURE ||
                update.status == PayloadTransferUpdate.Status.CANCELED
            ) {
                val meta = incomingMetaByPayloadId.remove(id)
                incomingFilePayloads.remove(id)
                val outFile = outgoingFilesByPayloadId[id]
                scope.launch {
                    historyDao.insert(
                        TransferHistoryEntity(
                            fileName = meta?.fileName ?: outFile?.name ?: "Transfer #$id",
                            filePath = outFile?.absolutePath.orEmpty(),
                            sizeBytes = meta?.sizeBytes ?: outFile?.length() ?: 0L,
                            direction = if (outFile != null) "SENT" else "RECEIVED",
                            peerName = _state.value.connectedDevice?.name ?: "Peer",
                            status = if (update.status == PayloadTransferUpdate.Status.CANCELED) "CANCELLED" else "FAILED"
                        )
                    )
                }
            }
        }
    }

    private fun maybeFinalizeReceived(payloadId: Long) {
        val meta = incomingMetaByPayloadId[payloadId] ?: return
        val payload = incomingFilePayloads[payloadId] ?: return
        val transfer = _state.value.activeTransfers.firstOrNull { it.id == payloadId.toString() }
        if (transfer != null && transfer.status != "COMPLETED") return

        scope.launch {
            val parcel = payload.asFile()?.asParcelFileDescriptor() ?: return@launch
            val safeName = FileUtils.sanitizeFileName(meta.fileName)
            val destFile = FileUtils.uniqueTargetFile(storageEngine.receivedDir, safeName)
            val tempFile = File(storageEngine.receivedDir, ".rx_${System.nanoTime()}.tmp")
            try {
                FileInputStream(parcel.fileDescriptor).use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var read = input.read(buf)
                        while (read != -1) {
                            output.write(buf, 0, read)
                            read = input.read(buf)
                        }
                        output.fd.sync()
                    }
                }
                val actualSha = FileUtils.computeSha256(tempFile).orEmpty()
                val integrityOk = meta.sha256.isBlank() || meta.sha256.equals(actualSha, ignoreCase = true)
                if (!integrityOk) {
                    tempFile.delete()
                    _state.update { it.copy(errorMessage = "Integrity check failed for ${safeName}. File discarded.") }
                    historyDao.insert(
                        TransferHistoryEntity(
                            fileName = safeName,
                            filePath = "",
                            sizeBytes = meta.sizeBytes,
                            direction = "RECEIVED",
                            peerName = _state.value.connectedDevice?.name ?: "Sender",
                            status = "FAILED",
                            sha256 = actualSha
                        )
                    )
                    return@launch
                }
                check(tempFile.renameTo(destFile)) { "Could not save received file" }
                historyDao.insert(
                    TransferHistoryEntity(
                        fileName = destFile.name,
                        filePath = destFile.absolutePath,
                        sizeBytes = destFile.length(),
                        direction = "RECEIVED",
                        peerName = _state.value.connectedDevice?.name ?: "Sender",
                        status = "COMPLETED",
                        sha256 = actualSha
                    )
                )
                val apkNote = if (destFile.extension.equals("apk", ignoreCase = true)) {
                    " (APK saved safely — never auto-executed)"
                } else ""
                _state.update { it.copy(statusMessage = "Saved ${destFile.name} to Received/$apkNote") }
            } catch (e: Exception) {
                tempFile.delete()
                _state.update { it.copy(errorMessage = "Save failed: ${e.localizedMessage}") }
            } finally {
                incomingMetaByPayloadId.remove(payloadId)
                incomingFilePayloads.remove(payloadId)
                runCatching { parcel.close() }
            }
        }
    }

    private fun upsertTransfer(transfer: ActiveTransfer) {
        _state.update { st ->
            val exists = st.activeTransfers.any { it.id == transfer.id }
            val list = if (exists) {
                st.activeTransfers.map { if (it.id == transfer.id) transfer else it }
            } else {
                listOf(transfer) + st.activeTransfers
            }
            st.copy(activeTransfers = list)
        }
    }
}
