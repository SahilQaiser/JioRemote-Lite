package com.jio.remotelite

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private val bluetoothRemote = BluetoothRemote()
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var pairedDevices = listOf<BluetoothDevice>()

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hide the action bar programmatically just to be safe
        supportActionBar?.hide()

        setContentView(R.layout.activity_main)

        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter

        val spinnerDevices = findViewById<Spinner>(R.id.spinnerDevices)
        val btnConnect = findViewById<Button>(R.id.btnConnect)

        checkPermissionsAndLoadDevices(spinnerDevices)

        btnConnect.setOnClickListener {
            val position = spinnerDevices.selectedItemPosition
            if (position >= 0 && position < pairedDevices.size) {
                val device = pairedDevices[position]
                btnConnect.text = "Connecting..."
                btnConnect.isEnabled = false

                bluetoothRemote.connect(device,
                    onSuccess = {
                        runOnUiThread {
                            btnConnect.text = "Connected"
                            btnConnect.setBackgroundColor(Color.parseColor("#28A745"))
                            Toast.makeText(this, "Connected!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onError = { err ->
                        runOnUiThread {
                            btnConnect.text = "Connect"
                            btnConnect.isEnabled = true
                            Toast.makeText(this, "Error: $err", Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        }

        // Row 1
        bindKey(R.id.btnPowerTv, 26) // KEYCODE_POWER
        bindKey(R.id.btnPowerStb, 176) // KEYCODE_STB_POWER
        // Row 2
        bindKey(R.id.btnColorRed, 183)
        bindKey(R.id.btnColorGreen, 184)
        bindKey(R.id.btnColorYellow, 185)
        bindKey(R.id.btnColorBlue, 186)
        // Row 3
        bindKey(R.id.btnRewind, 89)
        bindKey(R.id.btnPlayPause, 85)
        bindKey(R.id.btnFastForward, 90)
        // Row 4
        bindKey(R.id.btnSource, 178) // TV_INPUT
        bindKey(R.id.btnRecord, 130) // MEDIA_RECORD
        bindKey(R.id.btnHelp, 259)   // HELP
        // Row 5
        bindKey(R.id.btnLiveTv, 170)
        bindKey(R.id.btnUp, 19)
        bindKey(R.id.btnJioTvPlus, 172) // GUIDE
        // Row 6
        bindKey(R.id.btnLeft, 21)
        bindKey(R.id.btnOk, 23)
        bindKey(R.id.btnRight, 22)
        // Row 7
        bindKey(R.id.btnBack, 4)
        bindKey(R.id.btnDown, 20)
        bindKey(R.id.btnHome, 3)
        // Row 8
        bindKey(R.id.btnVolUp, 24)
        bindKey(R.id.btnVolDown, 25)
        bindKey(R.id.btnMic, 231) // VOICE_ASSIST
        bindKey(R.id.btnMute, 164)
        bindKey(R.id.btnChUp, 166)
        bindKey(R.id.btnChDown, 167)
        // Apps
        bindApp(R.id.btnHotstar, "in.startv.hotstar")
        bindApp(R.id.btnNetflix, "com.netflix.ninja")
        bindApp(R.id.btnJioCinema, "com.jio.media.stb.ondemand")

        // STB relies on dynamic fetching for YouTube. If "openApp" fails, it opens JioStore.
        // The safest workaround is forcing the STB browser/wrapper using deep links via Cast.
        findViewById<Button>(R.id.btnYoutube).setOnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            bluetoothRemote.sendShareLink("https://www.youtube.com/tv")
        }

        // --- Custom App Logic ---
        loadCustomApps()
        findViewById<Button>(R.id.btnAddApp).setOnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            showAddAppDialog()
        }

        // Numpad
        bindKey(R.id.btnNum1, 8)
        bindKey(R.id.btnNum2, 9)
        bindKey(R.id.btnNum3, 10)
        bindKey(R.id.btnNum4, 11)
        bindKey(R.id.btnNum5, 12)
        bindKey(R.id.btnNum6, 13)
        bindKey(R.id.btnNum7, 14)
        bindKey(R.id.btnNum8, 15)
        bindKey(R.id.btnNum9, 16)
        bindKey(R.id.btnNum0, 7)
        bindKey(R.id.btnProfile, 288) // PROFILE_SWITCH
        bindKey(R.id.btnInfo, 165) // INFO

        // Send Text & Cast Link
        val inputField = findViewById<EditText>(R.id.inputField)
        findViewById<Button>(R.id.btnSendText).setOnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            val text = inputField.text.toString()
            if (text.isNotEmpty()) {
                bluetoothRemote.sendKeystroke(text)
                inputField.text.clear()
            }
        }

        findViewById<Button>(R.id.btnCastLink).setOnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            val text = inputField.text.toString()
            if (text.isNotEmpty()) {
                // Ensure it has a protocol if it looks like a URL
                val urlToCast = if (!text.startsWith("http://") && !text.startsWith("https://")) {
                    "https://$text"
                } else {
                    text
                }
                bluetoothRemote.sendShareLink(urlToCast)
                inputField.text.clear()
            }
        }

        // Touchpad Logic (with Tap-to-Click)
        var lastX = 0f
        var lastY = 0f
        var isDragging = false
        var downTime = 0L

        findViewById<View>(R.id.touchpadArea).setOnTouchListener { view, event ->
            // Prevent the parent ScrollView from scrolling when we are swiping on the touchpad
            view.parent.requestDisallowInterceptTouchEvent(true)

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.x
                    lastY = event.y
                    isDragging = false
                    downTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.x - lastX).toInt()
                    val dy = (event.y - lastY).toInt()
                    // Add a small deadzone (2px) to prevent accidental drags while tapping
                    if (Math.abs(dx) > 2 || Math.abs(dy) > 2) {
                        isDragging = true
                        bluetoothRemote.sendMouseMove(dx, dy)
                        lastX = event.x
                        lastY = event.y
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    // Allow the ScrollView to scroll again once the user lifts their finger
                    view.parent.requestDisallowInterceptTouchEvent(false)

                    val upTime = System.currentTimeMillis()
                    // If it was a quick tap (< 200ms) and the finger didn't drag, send a left-click
                    if (!isDragging && (upTime - downTime) < 200) {
                        view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                        bluetoothRemote.sendMouseClick()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun bindKey(id: Int, keyCode: Int) {
        findViewById<Button>(id).setOnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            bluetoothRemote.sendRemoteEvent(keyCode)
        }
    }

    private fun bindApp(id: Int, packageName: String) {
        findViewById<Button>(id).setOnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            bluetoothRemote.openApp(packageName)
        }
    }

    @SuppressLint("MissingPermission")
    private fun checkPermissionsAndLoadDevices(spinner: Spinner) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
                return
            }
        }

        val devices = bluetoothAdapter?.bondedDevices
        if (devices != null && devices.isNotEmpty()) {
            pairedDevices = devices.toList()
            val deviceNames = pairedDevices.map { it.name ?: it.address }

            val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, deviceNames) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val view = super.getView(position, convertView, parent) as TextView
                    view.setTextColor(Color.WHITE)
                    return view
                }
            }
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinner.adapter = adapter
        } else {
            Toast.makeText(this, "No paired Bluetooth devices found.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        bluetoothRemote.disconnect()
    }

    private fun showAddAppDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 40, 50, 10)
        }

        val nameInput = EditText(this).apply {
            hint = "Button Name (e.g. Spotify)"
        }
        val urlInput = EditText(this).apply {
            hint = "URL (e.g. open.spotify.com)"
        }

        layout.addView(nameInput)
        layout.addView(urlInput)

        AlertDialog.Builder(this)
            .setTitle("Add Custom Shortcut")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val name = nameInput.text.toString().trim()
                val url = urlInput.text.toString().trim()
                if (name.isNotEmpty() && url.isNotEmpty()) {
                    saveAndAddCustomApp(name, url)
                } else {
                    Toast.makeText(this, "Name and URL cannot be empty", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun saveAndAddCustomApp(name: String, url: String) {
        val prefs = getSharedPreferences("CustomApps", Context.MODE_PRIVATE)
        val currentApps = prefs.getStringSet("apps", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        currentApps.add("$name|$url")
        prefs.edit().putStringSet("apps", currentApps).apply()

        addAppButtonToGrid(name, url)
    }

    private fun loadCustomApps() {
        val prefs = getSharedPreferences("CustomApps", Context.MODE_PRIVATE)
        val currentApps = prefs.getStringSet("apps", setOf()) ?: setOf()
        for (app in currentApps) {
            val parts = app.split("|", limit = 2)
            if (parts.size == 2) {
                addAppButtonToGrid(parts[0], parts[1])
            }
        }
    }

    private fun addAppButtonToGrid(name: String, url: String) {
        val btn = androidx.appcompat.widget.AppCompatButton(this).apply {
            val currentBtn = this
            text = name
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.btn_bg)
            isAllCaps = false
            textSize = 12f

            setOnClickListener { view ->
                view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                val urlToCast = if (!url.startsWith("http://") && !url.startsWith("https://")) "https://$url" else url
                bluetoothRemote.sendShareLink(urlToCast)
                Toast.makeText(this@MainActivity, "Casting $name...", Toast.LENGTH_SHORT).show()
            }

            setOnLongClickListener { view ->
                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Remove $name?")
                    .setMessage("Do you want to delete this custom shortcut?")
                    .setPositiveButton("Remove") { _, _ ->
                        try {
                            val appsGrid = findViewById<GridLayout>(R.id.appsGrid)
                            appsGrid.removeView(currentBtn)
                            removeCustomApp(name, url)
                        } catch (e: Exception) {
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("Error Deleting Button")
                                .setMessage(e.toString())
                                .setPositiveButton("OK", null)
                                .show()
                        }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
                true
            }
        }

        val density = resources.displayMetrics.density
        val params = GridLayout.LayoutParams().apply {
            width = 0
            height = (45 * density).toInt()
            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
        }
        btn.layoutParams = params

        val appsGrid = findViewById<GridLayout>(R.id.appsGrid)
        val addBtnIndex = appsGrid.indexOfChild(findViewById(R.id.btnAddApp))
        appsGrid.addView(btn, if (addBtnIndex >= 0) addBtnIndex else appsGrid.childCount)
    }

    private fun removeCustomApp(name: String, url: String) {
        val prefs = getSharedPreferences("CustomApps", Context.MODE_PRIVATE)
        val currentApps = prefs.getStringSet("apps", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        currentApps.remove("$name|$url")
        prefs.edit().putStringSet("apps", currentApps).apply()
    }
}