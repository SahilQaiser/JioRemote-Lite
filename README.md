# JioRemote Lite 📺

A lightweight, privacy-focused, and open-source Android remote control for the Jio Set-Top Box (STB). 

This app was built to replace the official JioHome remote app by completely stripping out all telemetry, aggressive background trackers, and data collection modules, while perfectly retaining all the smart remote functionality you need.

![Jio Remote Interface](51q7-Xxcr1L.webp)

## ✨ Features
* **Zero Telemetry:** Completely isolated Bluetooth RFCOMM protocol implementation. No background data mining, no analytics, and no ads.
* **Classic Remote Layout:** Familiar D-Pad, Volume, Channel, and Media keys modeled after the physical remote.
* **Smart Touchpad:** Swipe to move the TV's mouse cursor, and tap to click.
* **Virtual Keyboard:** Type text directly on your phone and instantly push it to the STB's search bar.
* **Haptic Feedback:** Every button press gives a satisfying vibration pulse for a real hardware feel.
* **Custom App Casting:** Create your own custom shortcut buttons. Pass any URL (e.g., `youtube.com/tv`), and the app will cast it directly to the STB's built-in browser/wrapper.

## 🚀 Basic Usage

### 1. Connecting to the TV
1. Go to your phone's main **Android Settings -> Bluetooth**.
2. Pair your phone with your Jio Set-Top Box.
3. Open **JioRemote Lite**.
4. Select your STB from the dropdown menu at the top of the app.
5. Tap **Connect**. The button will turn green once the RFCOMM socket is established.

### 2. Using the Smart Touchpad
* **Move Cursor:** Drag your finger around the dark grey "Touchpad" area.
* **Click:** Quickly tap the touchpad (without dragging) to send a left-click command to the TV.

### 3. Adding Custom App Shortcuts
Want a dedicated button for a streaming site that isn't included by default?
1. Scroll down to the App Shortcuts grid and tap **+ Add App**.
2. Enter a friendly name (e.g., `Spotify`).
3. Enter the URL you want to cast (e.g., `open.spotify.com`).
4. Tap **Save**. A new button will instantly appear in your grid!
5. *Note: You can Long-Press any custom button to delete it.*

## 🛠 Technical Details
This app communicates directly with the Jio STB via standard Bluetooth SPP (Serial Port Profile). It reverse-engineers the 6-byte payload structure required by the STB for hardware keycodes, avoiding the need for proprietary wrapper SDKs.