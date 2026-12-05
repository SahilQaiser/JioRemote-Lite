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
import java.util.concurrent.Executors

class BluetoothRemote {
    private var socket: BluetoothSocket? = null
    private var outStream: DataOutputStream? = null

    // Single thread ensures packets are sent strictly in order without interleaving bytes
    private val ioExecutor = Executors.newSingleThreadExecutor()

    // Standard SPP UUID
    private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice, onSuccess: () -> Unit, onError: (String) -> Unit) {
        ioExecutor.execute {
            try {
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket?.connect()
                outStream = DataOutputStream(socket?.outputStream)
                onSuccess()
            } catch (e: IOException) {
                Log.e("BluetoothRemote", "Connection failed", e)
                onError(e.message ?: "Unknown error")
                disconnectInternal()
            }
        }
    }

    fun disconnect() {
        ioExecutor.execute { disconnectInternal() }
    }

    private fun disconnectInternal() {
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
     * Synchronously writes the header and payload to the stream.
     * MUST be called from within the ioExecutor.
     */
    private fun writePacketSync(packetType: Int, payload: ByteArray) {
        if (!isConnected()) return
        try {
            val length = payload.size + 1
            outStream?.writeShort(length)
            outStream?.writeByte(packetType)
            outStream?.write(payload)
            outStream?.flush()
        } catch (e: IOException) {
            Log.e("BluetoothRemote", "Failed to send packet", e)
            disconnectInternal()
        }
    }

    /**
     * Mouse Movement (Packet Type 0x1E / 30)
     */
    fun sendMouseMove(x: Int, y: Int) {
        ioExecutor.execute {
            val payloadStream = ByteArrayOutputStream()
            val payloadOut = DataOutputStream(payloadStream)
            payloadOut.writeByte(0x02) // Action Type: Move
            payloadOut.writeShort(0)   // Zg
            payloadOut.writeShort(1)   // V
            payloadOut.writeInt(x)     // X coord
            payloadOut.writeInt(y)     // Y coord
            writePacketSync(30, payloadStream.toByteArray())
        }
    }

    /**
     * D-Pad / Remote Events like UP, DOWN, OK, VOL_UP, etc. (Packet Type 0x07 / 7)
     */
    fun sendRemoteEvent(keyCode: Int) {
        ioExecutor.execute {
            // Action 1: Press
            val pressStream = ByteArrayOutputStream()
            DataOutputStream(pressStream).apply { writeShort(keyCode); writeInt(1) }
            writePacketSync(7, pressStream.toByteArray())

            // Short delay to mimic physical button press
            Thread.sleep(100)

            // Action 0: Release
            val releaseStream = ByteArrayOutputStream()
            DataOutputStream(releaseStream).apply { writeShort(keyCode); writeInt(0) }
            writePacketSync(7, releaseStream.toByteArray())
        }
    }

    /**
     * Keystroke / Text Input (Packet Type 0x0F / 15)
     */
    fun sendKeystroke(text: String) {
        ioExecutor.execute {
            // Send each character individually, in perfect order
            for (char in text) {
                try {
                    // Standard URLEncoder turns spaces into "+", but Android TV expects "%20"
                    val encoded = URLEncoder.encode(char.toString(), "UTF-8").replace("+", "%20")
                    writePacketSync(15, encoded.toByteArray(Charsets.UTF_8))
                    // Tiny delay so the STB's input buffer doesn't choke on pasted words
                    Thread.sleep(30)
                } catch (e: Exception) {
                    Log.e("BluetoothRemote", "Encoding error", e)
                }
            }
        }
    }

    /**
     * Mouse Click Event (Packet Type 0x05 / 5)
     */
    fun sendMouseClick() {
        ioExecutor.execute {
            // Action 0: Mouse Down
            val downStream = ByteArrayOutputStream()
            DataOutputStream(downStream).apply { writeByte(1); writeShort(0x110); writeInt(0) }
            writePacketSync(5, downStream.toByteArray())

            Thread.sleep(50)

            // Action 1: Mouse Up
            val upStream = ByteArrayOutputStream()
            DataOutputStream(upStream).apply { writeByte(1); writeShort(0x110); writeInt(1) }
            writePacketSync(5, upStream.toByteArray())
        }
    }

    /**
     * Share / Cast Link (Packet Type 0x3D / 61)
     */
    fun sendShareLink(url: String) {
        ioExecutor.execute {
            writePacketSync(61, url.toByteArray(Charsets.UTF_8))
        }
    }

    /**
     * Open an Application by package name (Packet Type 0x22 / 34)
     */
    fun openApp(packageName: String) {
        ioExecutor.execute {
            writePacketSync(34, packageName.toByteArray(Charsets.UTF_8))
        }
    }

    /**
     * Custom Action (Packet Type 0x0C / 12)
     * actionType: 1 = SEND_BROADCAST, 2 = START_ACTIVITY, 3 = START_SERVICE, 4 = PAUSE_GAME
     */
    fun sendCustomAction(actionType: Int, actionStr: String, componentStr: String, extras: List<String> = emptyList()) {
        ioExecutor.execute {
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

            writePacketSync(12, payloadStream.toByteArray())
        }
    }
}