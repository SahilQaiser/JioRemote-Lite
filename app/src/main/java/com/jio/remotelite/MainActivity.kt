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
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import com.google.android.material.tabs.TabLayout

class MainActivity : AppCompatActivity() {

    private val bluetoothRemote = BluetoothRemote()
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var pairedDevices = listOf<BluetoothDevice>()

    private var isChildLockActive = false
    private var childLockThread: Thread? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        setContentView(R.layout.activity_main)

        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter

        // Global Header
        val spinnerDevices = findViewById<Spinner>(R.id.spinnerDevices)
        val btnConnect = findViewById<Button>(R.id.btnConnect)
        val switchMode = findViewById<SwitchCompat>(R.id.switchMode)
        val layoutClassic = findViewById<View>(R.id.layoutClassic)
        val layoutModern = findViewById<View>(R.id.layoutModern)

        checkPermissionsAndLoadDevices(spinnerDevices)

        switchMode.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                layoutClassic.visibility = View.GONE
                layoutModern.visibility = View.VISIBLE
            } else {
                layoutClassic.visibility = View.VISIBLE
                layoutModern.visibility = View.GONE
            }
        }

        btnConnect.setOnClickListener {
            val position = spinnerDevices.selectedItemPosition
            if (position >= 0 && position < pairedDevices.size) {
                val device = pairedDevices[position]
                btnConnect.text = "..."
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

        // Setup Modern Tabs
        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)
        val tabViews = listOf(
            findViewById<View>(R.id.tabPower),
            findViewById<View>(R.id.tabMedia),
            findViewById<View>(R.id.tabNav),
            findViewById<View>(R.id.tabVolCh),
            findViewById<View>(R.id.tabApps),
            findViewById<View>(R.id.tabSmart),
            findViewById<View>(R.id.tabNumpad)
        )

        val tabNames = listOf("⚡ Power", "🎬 Media", "🕹️ Nav", "🔊 Audio/TV", "📱 Apps", "🖱️ Smart", "🔢 Numpad")
        for (name in tabNames) {
            tabLayout.addTab(tabLayout.newTab().setText(name))
        }

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                tab?.position?.let { pos ->
                    tabViews.forEachIndexed { index, view ->
                        view.visibility = if (index == pos) View.VISIBLE else View.GONE
                    }
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        // --- Bind Keys (Supports multiple IDs for Classic & Modern) ---
        // Row 1
        bindKey(26, R.id.btnPowerTv, R.id.btnPowerTvMod)
        bindKey(176, R.id.btnPowerStb, R.id.btnPowerStbMod)
        // Row 2
        bindKey(183, R.id.btnColorRed, R.id.btnColorRedMod)
        bindKey(184, R.id.btnColorGreen, R.id.btnColorGreenMod)
        bindKey(185, R.id.btnColorYellow, R.id.btnColorYellowMod)
        bindKey(186, R.id.btnColorBlue, R.id.btnColorBlueMod)
        // Row 3
        bindKey(89, R.id.btnRewind, R.id.btnRewindMod)
        bindKey(85, R.id.btnPlayPause, R.id.btnPlayPauseMod)
        bindKey(90, R.id.btnFastForward, R.id.btnFastForwardMod)
        // Row 4
        bindKey(178, R.id.btnSource, R.id.btnSourceMod)
        bindKey(130, R.id.btnRecord, R.id.btnRecordMod)
        bindKey(259, R.id.btnHelp, R.id.btnHelpMod)
        // Row 5
        bindKey(170, R.id.btnLiveTv, R.id.btnLiveTvMod)
        bindKey(19, R.id.btnUp, R.id.btnUpMod)
        bindKey(172, R.id.btnJioTvPlus, R.id.btnJioTvPlusMod)
        // Row 6
        bindKey(21, R.id.btnLeft, R.id.btnLeftMod)
        bindKey(23, R.id.btnOk, R.id.btnOkMod)
        bindKey(22, R.id.btnRight, R.id.btnRightMod)
        // Row 7
        bindKey(4, R.id.btnBack, R.id.btnBackMod)
        bindKey(20, R.id.btnDown, R.id.btnDownMod)
        bindKey(3, R.id.btnHome, R.id.btnHomeMod)
        // Row 8
        bindKey(24, R.id.btnVolUp, R.id.btnVolUpMod)
        bindKey(25, R.id.btnVolDown, R.id.btnVolDownMod)
        bindKey(231, R.id.btnMic, R.id.btnMicMod)
        bindKey(164, R.id.btnMute, R.id.btnMuteMod)
        bindKey(166, R.id.btnChUp, R.id.btnChUpMod)
        bindKey(167, R.id.btnChDown, R.id.btnChDownMod)

        // Numpad
        bindKey(8, R.id.btnNum1, R.id.btnNum1Mod)
        bindKey(9, R.id.btnNum2, R.id.btnNum2Mod)
        bindKey(10, R.id.btnNum3, R.id.btnNum3Mod)
        bindKey(11, R.id.btnNum4, R.id.btnNum4Mod)
        bindKey(12, R.id.btnNum5, R.id.btnNum5Mod)
        bindKey(13, R.id.btnNum6, R.id.btnNum6Mod)
        bindKey(14, R.id.btnNum7, R.id.btnNum7Mod)
        bindKey(15, R.id.btnNum8, R.id.btnNum8Mod)
        bindKey(16, R.id.btnNum9, R.id.btnNum9Mod)
        bindKey(7, R.id.btnNum0, R.id.btnNum0Mod)
        bindKey(288, R.id.btnProfile, R.id.btnProfileMod)
        bindKey(165, R.id.btnInfo, R.id.btnInfoMod)

        // Apps
        bindApp("in.startv.hotstar", R.id.btnHotstar, R.id.btnHotstarMod)
        bindApp("com.netflix.ninja", R.id.btnNetflix, R.id.btnNetflixMod)
        bindApp("com.jio.media.stb.ondemand", R.id.btnJioCinema, R.id.btnJioCinemaMod)

        bindCast("https://www.youtube.com/tv", R.id.btnYoutube, R.id.btnYoutubeMod)

        // Custom App Logic
        loadCustomApps()
        val addCustomAppListener = View.OnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            showAddAppDialog()
        }
        findViewById<Button>(R.id.btnAddApp)?.setOnClickListener(addCustomAppListener)
        findViewById<Button>(R.id.btnAddAppMod)?.setOnClickListener(addCustomAppListener)

        // Child Lock Logic (Brute-Force Jammer)
        val switchChildLock = findViewById<SwitchCompat>(R.id.switchChildLock)
        switchChildLock.setOnCheckedChangeListener { view, isChecked ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            isChildLockActive = isChecked

            if (isChecked) {
                Toast.makeText(this, "Child Lock ON (Jamming Input)", Toast.LENGTH_SHORT).show()
                startChildLockJammer()
            } else {
                Toast.makeText(this, "Child Lock OFF", Toast.LENGTH_SHORT).show()
                stopChildLockJammer()
            }
        }

        // Smart Controls (Text & Cast)
        setupInputHandlers(R.id.inputField, R.id.btnSendText, R.id.btnCastLink)
        setupInputHandlers(R.id.inputFieldMod, R.id.btnSendTextMod, R.id.btnCastLinkMod)

        // Touchpad Logic
        setupTouchpad(R.id.touchpadArea)
        setupTouchpad(R.id.touchpadAreaMod)
    }

    private fun bindKey(keyCode: Int, vararg ids: Int) {
        for (id in ids) {
            findViewById<Button>(id)?.setOnClickListener { view ->
                view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                bluetoothRemote.sendRemoteEvent(keyCode)
            }
        }
    }

    private fun bindApp(packageName: String, vararg ids: Int) {
        for (id in ids) {
            findViewById<Button>(id)?.setOnClickListener { view ->
                view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                bluetoothRemote.openApp(packageName)
            }
        }
    }

    private fun bindCast(url: String, vararg ids: Int) {
        for (id in ids) {
            findViewById<Button>(id)?.setOnClickListener { view ->
                view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                bluetoothRemote.sendShareLink(url)
            }
        }
    }

    private fun setupInputHandlers(inputId: Int, sendBtnId: Int, castBtnId: Int) {
        val inputField = findViewById<EditText>(inputId)
        findViewById<Button>(sendBtnId)?.setOnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            val text = inputField.text.toString()
            if (text.isNotEmpty()) {
                bluetoothRemote.sendKeystroke(text)
                inputField.text.clear()
            }
        }
        findViewById<Button>(castBtnId)?.setOnClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            val text = inputField.text.toString()
            if (text.isNotEmpty()) {
                val urlToCast = if (!text.startsWith("http://") && !text.startsWith("https://")) "https://$text" else text
                bluetoothRemote.sendShareLink(urlToCast)
                inputField.text.clear()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTouchpad(id: Int) {
        var lastX = 0f
        var lastY = 0f
        var isDragging = false
        var downTime = 0L

        findViewById<View>(id)?.setOnTouchListener { view, event ->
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
                    if (Math.abs(dx) > 2 || Math.abs(dy) > 2) {
                        isDragging = true
                        bluetoothRemote.sendMouseMove(dx, dy)
                        lastX = event.x
                        lastY = event.y
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.parent.requestDisallowInterceptTouchEvent(false)
                    val upTime = System.currentTimeMillis()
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
        val nameInput = EditText(this).apply { hint = "Button Name (e.g. Spotify)" }
        val urlInput = EditText(this).apply { hint = "URL (e.g. open.spotify.com)" }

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
        val createBtn = { isModern: Boolean ->
            androidx.appcompat.widget.AppCompatButton(this).apply {
                val currentBtn = this
                text = name
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.btn_bg)
                isAllCaps = false
                textSize = if (isModern) 16f else 12f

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
                                (currentBtn.parent as? ViewGroup)?.removeView(currentBtn)
                                removeCustomApp(name, url)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                    true
                }
            }
        }

        val density = resources.displayMetrics.density

        // Add to Classic Grid
        val btnClassic = createBtn(false)
        val paramsClassic = GridLayout.LayoutParams().apply {
            width = 0
            height = (45 * density).toInt()
            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
        }
        btnClassic.layoutParams = paramsClassic
        val appsGrid = findViewById<GridLayout>(R.id.appsGrid)
        val addBtnIndex = appsGrid.indexOfChild(findViewById(R.id.btnAddApp))
        appsGrid.addView(btnClassic, if (addBtnIndex >= 0) addBtnIndex else appsGrid.childCount)

        // Add to Modern Grid
        val btnModern = createBtn(true)
        val paramsModern = GridLayout.LayoutParams().apply {
            width = 0
            height = (70 * density).toInt() // Taller button in modern view
            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins((8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
        }
        btnModern.layoutParams = paramsModern
        val appsGridMod = findViewById<GridLayout>(R.id.appsGridMod)
        val addBtnIndexMod = appsGridMod.indexOfChild(findViewById(R.id.btnAddAppMod))
        appsGridMod.addView(btnModern, if (addBtnIndexMod >= 0) addBtnIndexMod else appsGridMod.childCount)
    }

    private fun removeCustomApp(name: String, url: String) {
        val prefs = getSharedPreferences("CustomApps", Context.MODE_PRIVATE)
        val currentApps = prefs.getStringSet("apps", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        currentApps.remove("$name|$url")
        prefs.edit().putStringSet("apps", currentApps).apply()

        // Need to remove from BOTH grids visually if we delete from one
        // A simple way without keeping references is just to trigger a re-load,
        // but since we remove the specific view dynamically, we might leave a ghost in the other tab.
        // A clean reload of the layout is easiest:
        recreate()
    }

    private fun startChildLockJammer() {
        if (childLockThread?.isAlive == true) return

        childLockThread = Thread {
            var toggle = true
            while (isChildLockActive) {
                try {
                    // Instead of kicking the user to the HOME screen, we send a micro mouse-jiggle.
                    // On Android TV, active mouse movement completely hijacks the input focus
                    // from the Leanback UI (D-pad arrows and OK button).
                    // This prevents children from clicking other videos or pausing,
                    // while letting the current YouTube/Netflix video play flawlessly!
                    if (toggle) {
                        bluetoothRemote.sendMouseMove(1, 1)
                    } else {
                        bluetoothRemote.sendMouseMove(-1, -1)
                    }
                    toggle = !toggle
                    Thread.sleep(100) // Rapid 100ms jiggle to maintain absolute mouse focus
                } catch (e: InterruptedException) {
                    break
                }
            }
        }
        childLockThread?.start()
    }

    private fun stopChildLockJammer() {
        isChildLockActive = false
        childLockThread?.interrupt()
        childLockThread = null
    }
}