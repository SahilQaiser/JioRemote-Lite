package com.jio.remotelite

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID

class BluetoothRemote {
    private var socket: BluetoothSocket? = null
    private var outStream: DataOutputStream? = null

    // Standard SPP UUID
    private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice, onSuccess: () -> Unit, onError: (String) -> Unit) {
        Thread {
            try {
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket?.connect()
                outStream = DataOutputStream(socket?.outputStream)
                onSuccess()
            } catch (e: IOException) {
                Log.e("BluetoothRemote", "Connection failed", e)
                onError(e.message ?: "Unknown error")
                disconnect()
            }
        }.start()
    }

    fun disconnect() {
        try {
            outStream?.close()
            socket?.close()
        } catch (e: IOException) {
            Log.e("BluetoothRemote", "Error closing socket", e)
        }
        outStream = null
        socket = null
    }

    fun isConnected(): Boolean = socket?.isConnected == true

    /**
     * Sends the universal 3-byte header followed by the payload
     */
    private fun sendPacket(packetType: Int, payload: ByteArray) {
        if (!isConnected()) return
        Thread {
            try {
                // Header: [2 bytes length of payload + 1 byte for type] [1 byte type]
                val length = payload.size + 1
                outStream?.writeShort(length)
                outStream?.writeByte(packetType)

                // Payload
                outStream?.write(payload)
                outStream?.flush()
            } catch (e: IOException) {
                Log.e("BluetoothRemote", "Failed to send packet", e)
                disconnect()
            }
        }.start()
    }

    /**
     * Mouse Movement (Packet Type 0x1E / 30)
     */
    fun sendMouseMove(x: Int, y: Int) {
        val payloadStream = ByteArrayOutputStream()
        val payloadOut = DataOutputStream(payloadStream)

        payloadOut.writeByte(0x02) // Action Type: Move
        payloadOut.writeShort(0)   // Zg
        payloadOut.writeShort(1)   // V
        payloadOut.writeInt(x)     // X coord
        payloadOut.writeInt(y)     // Y coord

        sendPacket(30, payloadStream.toByteArray())
    }

    /**
     * D-Pad / Remote Events like UP, DOWN, OK, VOL_UP, etc. (Packet Type 0x07 / 7)
     */
    fun sendRemoteEvent(keyCode: Int) {
        Thread {
            // Action 1: Press
            sendRemoteEventPayload(keyCode, 1)
            Thread.sleep(150) // 150ms delay matching original app behavior
            // Action 0: Release
            sendRemoteEventPayload(keyCode, 0)
        }.start()
    }

    private fun sendRemoteEventPayload(keyCode: Int, action: Int) {
        if (!isConnected()) return
        val payloadStream = ByteArrayOutputStream()
        val payloadOut = DataOutputStream(payloadStream)

        // Exact structure from fj8.smali (Short vx, Int ey)
        payloadOut.writeShort(keyCode)
        payloadOut.writeInt(action)

        sendPacket(7, payloadStream.toByteArray())
    }

    /**
     * Keystroke / Text Input (Packet Type 0x0F / 15)
     */
    fun sendKeystroke(text: String) {
        try {
            val encoded = URLEncoder.encode(text, "UTF-8")
            sendPacket(15, encoded.toByteArray(Charsets.UTF_8))
        } catch (e: Exception) {
            Log.e("BluetoothRemote", "Encoding error", e)
        }
    }

    /**
     * Mouse Click Event (Packet Type 0x05 / 5)
     */
    fun sendMouseClick() {
        Thread {
            // Action 0: Mouse Down
            sendMouseEventPayload(0)
            Thread.sleep(50)
            // Action 1: Mouse Up
            sendMouseEventPayload(1)
        }.start()
    }

    private fun sendMouseEventPayload(action: Int) {
        val payloadStream = ByteArrayOutputStream()
        val payloadOut = DataOutputStream(payloadStream)

        payloadOut.writeByte(1)       // ey
        payloadOut.writeShort(0x110)  // XA
        payloadOut.writeInt(action)   // Zg

        sendPacket(5, payloadStream.toByteArray())
    }

    /**
     * Share / Cast Link (Packet Type 0x3D / 61)
     */
    fun sendShareLink(url: String) {
        sendPacket(61, url.toByteArray(Charsets.UTF_8))
    }

    /**
     * Open an Application by package name (Packet Type 0x22 / 34)
     */
    fun openApp(packageName: String) {
        sendPacket(34, packageName.toByteArray(Charsets.UTF_8))
    }

    /**
     * Custom Action (Packet Type 0x0C / 12)
     * actionType: 1 = SEND_BROADCAST, 2 = START_ACTIVITY, 3 = START_SERVICE, 4 = PAUSE_GAME
     */
    fun sendCustomAction(actionType: Int, actionStr: String, componentStr: String, extras: List<String> = emptyList()) {
        val payloadStream = ByteArrayOutputStream()
        val payloadOut = DataOutputStream(payloadStream)

        payloadOut.writeInt(actionType)
        // From y12.smali: append 0x30 (character '0') or null byte as string terminator
        payloadOut.writeBytes(actionStr + 0x0.toChar())
        payloadOut.writeBytes(componentStr + 0x0.toChar())

        payloadOut.writeInt(extras.size)
        for (extra in extras) {
            payloadOut.writeBytes(extra + 0x0.toChar())
        }

        sendPacket(12, payloadStream.toByteArray())
    }
}