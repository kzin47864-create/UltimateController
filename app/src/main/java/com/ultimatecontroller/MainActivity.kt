package com.ultimatecontroller

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothProfile
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executor

class MainActivity : Activity() {
    private var hid: BluetoothHidDevice? = null
    private var connected: BluetoothDevice? = null
    private lateinit var status: TextView
    private val executor = Executor { it.run() }

    private val descriptor = byteArrayOf(
        0x05, 0x01, 0x09, 0x05, 0xA1.toByte(), 0x01,
        0x15, 0x00, 0x25, 0x01, 0x35, 0x00, 0x45, 0x01,
        0x75, 0x01, 0x95.toByte(), 0x10, 0x05, 0x09, 0x19, 0x01, 0x29, 0x10,
        0x81.toByte(), 0x02, 0x05, 0x01, 0x15, 0x81.toByte(), 0x25, 0x7F,
        0x75, 0x08, 0x95.toByte(), 0x04, 0x09, 0x30, 0x09, 0x31, 0x09, 0x33, 0x09, 0x34,
        0x81.toByte(), 0x02, 0xC0.toByte()
    )

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            runOnUiThread { status.text = if (registered) "Controle Bluetooth pronto. Emparelhe na TV." else "Registro Bluetooth encerrado." }
        }
        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            if (state == BluetoothProfile.STATE_CONNECTED) connected = device
            if (state == BluetoothProfile.STATE_DISCONNECTED && connected == device) connected = null
            runOnUiThread { status.text = when (state) {
                BluetoothProfile.STATE_CONNECTED -> "Conectado: ${safeName(device)}"
                BluetoothProfile.STATE_CONNECTING -> "Conectando..."
                BluetoothProfile.STATE_DISCONNECTED -> "Desconectado. Emparelhe nas configurações da TV."
                else -> "Bluetooth: estado $state"
            } }
        }
    }

    private fun safeName(device: BluetoothDevice): String = try { device.name ?: "TV" } catch (_: SecurityException) { "TV" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE), 10)
        } else startHid()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 10 && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) startHid()
        else status.text = "Permissão Bluetooth necessária."
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(18, 12, 18, 12) }
        status = TextView(this).apply { text = "Iniciando controle..."; textSize = 18f; gravity = Gravity.CENTER }
        root.addView(status, LinearLayout.LayoutParams(-1, 0, 1f))
        val row1 = LinearLayout(this).apply { gravity = Gravity.CENTER }
        row1.addView(keyButton("▲", 12)); row1.addView(keyButton("Y", 3)); row1.addView(keyButton("X", 2))
        root.addView(row1)
        val row2 = LinearLayout(this).apply { gravity = Gravity.CENTER }
        row2.addView(keyButton("◀", 13)); row2.addView(keyButton("▼", 14)); row2.addView(keyButton("▶", 15))
        row2.addView(keyButton("A", 0)); row2.addView(keyButton("B", 1))
        root.addView(row2)
        val row3 = LinearLayout(this).apply { gravity = Gravity.CENTER }
        row3.addView(keyButton("L1", 4)); row3.addView(keyButton("R1", 5)); row3.addView(keyButton("START", 7)); row3.addView(keyButton("SELECT", 6))
        root.addView(row3)
        val connect = Button(this).apply { text = "Ativar / reconectar Bluetooth"; setOnClickListener { startHid() } }
        root.addView(connect)
        setContentView(root)
    }

    private fun keyButton(label: String, index: Int): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            minWidth = 76
            minHeight = 64
            setOnTouchListener { _, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> { sendButton(index, true); true }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> { sendButton(index, false); true }
                    else -> true
                }
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(4, 4, 4, 4) }
        }
    }

    private fun startHid() {
        if (Build.VERSION.SDK_INT < 28) { status.text = "Este Android não oferece Bluetooth HID."; return }
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE), 10); return
        }
        val adapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
        if (adapter == null) { status.text = "Bluetooth não disponível neste celular."; return }
        status.text = "Solicitando perfil de controle Bluetooth..."
        try {
            adapter.getProfileProxy(this, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    if (profile != BluetoothProfile.HID_DEVICE) return
                    hid = proxy as BluetoothHidDevice
                    val sdp = BluetoothHidDeviceAppSdpSettings("Ultimate Controller", "Controle Bluetooth para jogos", "ChatGPT", BluetoothHidDevice.SUBCLASS1_GAMEPAD, descriptor)
                    val ok = hid?.registerApp(sdp, null, null, executor, callback) ?: false
                    runOnUiThread { status.text = if (ok) "Registrando controle. Agora procure 'Ultimate Controller' na TV." else "Não foi possível registrar HID neste celular." }
                }
                override fun onServiceDisconnected(profile: Int) { hid = null; connected = null }
            }, BluetoothProfile.HID_DEVICE)
        } catch (e: SecurityException) { status.text = "Permissão Bluetooth negada." }
        catch (e: Exception) { status.text = "Falha ao iniciar Bluetooth: ${e.message}" }
    }

    private fun sendButton(index: Int, pressed: Boolean) {
        val device = connected ?: return
        val data = ByteArray(5)
        if (pressed && index in 0..15) data[index / 8] = (1 shl (index % 8)).toByte()
        try { hid?.sendReport(device, 1, data) } catch (_: Exception) { }
    }

    override fun onDestroy() {
        try { hid?.unregisterApp() } catch (_: Exception) { }
        super.onDestroy()
    }
}
