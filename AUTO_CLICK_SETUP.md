# Auto-Click Record Button Setup Guide

This guide explains how to set up and use the automatic record button clicking feature for your Google Pixel 7 Pro.

## What Was Created

I've implemented an Accessibility Service that automatically clicks the record button in the Google Phone app when a call is connected.

### Files Created:
1. **AutoClickRecordService.java** - The main accessibility service
2. **AccessibilityHelper.java** - Helper class for checking service status
3. **accessibility_service_config.xml** - Service configuration
4. Updated **AndroidManifest.xml** - Added service declaration

## How It Works

The service monitors the Google Phone app (com.google.android.dialer) for:
- Window state changes (when call screen appears)
- Window content changes (when UI updates)
- It searches for the record button by text, content description, or resource ID
- When found, it automatically clicks it

The service looks for buttons with these identifiers:
- Text: "Record", "Start recording", "Record call"
- Content descriptions: "Record button", "Start recording"
- Resource IDs containing: "record", "record_button", "btn_record"

## Setup Instructions

### Step 1: Build and Install the App
```bash
# Build the app
./gradlew assembleDebug

# Install on your Pixel 7 Pro
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Step 2: Enable the Accessibility Service
1. Open **Settings** on your Pixel 7 Pro
2. Go to **Accessibility**
3. Scroll down to **Downloaded apps** section
4. Find and tap **Call Recorder**
5. Find **AutoClickRecordService**
6. Toggle it **ON**
7. Confirm by tapping **Allow** in the dialog

### Step 3: Grant Required Permissions
Make sure the app has:
- Phone permission (to detect calls)
- Microphone permission (if you want to record audio)
- Notification permission (for foreground service)

### Step 4: Test It
1. Make or receive a phone call
2. Watch as the record button is automatically clicked
3. Check logcat for debug messages:
```bash
adb logcat -s AutoClickRecordService:*
```

## Using the Helper Class

If you want to add UI to check the service status in MainActivity, use the helper:

```java
// Check if service is enabled
boolean enabled = AccessibilityHelper.isAccessibilityServiceEnabled(this);

// Open accessibility settings
AccessibilityHelper.openAccessibilitySettings(this);

// Get status message
String status = AccessibilityHelper.getStatusMessage(this);
```

## Important Notes

### For Google Pixel 7 Pro:
- Your device likely runs Android 13 or 14
- The Google Phone app has built-in call recording (in supported regions)
- This service automates clicking the record button in that app

### Limitations:
- The service only works when the Google Phone app is active
- It has a 5-second cooldown between clicks to prevent multiple clicks
- Button identifiers may vary with different Phone app versions
- If Google changes the UI, the button identifiers might need updating

### Privacy:
- The service ONLY monitors the Phone app (com.google.android.dialer)
- It does NOT access any other apps
- It does NOT collect or transmit any data
- It only performs click actions, no data reading

## Troubleshooting

### Service not clicking the button:
1. **Check logcat** to see what the service detects:
   ```bash
   adb logcat -s AutoClickRecordService:*
   ```

2. **Verify button identifiers**: The button text/ID might be different. To find it:
   ```bash
   adb shell uiautomator dump
   adb pull /sdcard/window_dump.xml
   # Open window_dump.xml and search for the record button
   ```

3. **Update button identifiers**: If the button has different text/ID, edit:
   - `RECORD_BUTTON_TEXTS`
   - `RECORD_BUTTON_DESCRIPTIONS`
   - `RECORD_BUTTON_IDS`

   in `AutoClickRecordService.java`

### Service keeps clicking:
- The service has a 5-second cooldown
- It resets when the call screen changes
- Check if multiple buttons match the identifiers

### Permission denied:
- Make sure you've enabled the service in Accessibility Settings
- The service needs to be explicitly enabled by the user

## Customization

### Change the target package:
Edit `PHONE_PACKAGE` in AutoClickRecordService.java:
```java
private static final String PHONE_PACKAGE = "com.your.phone.app";
```

### Adjust cooldown time:
```java
private static final long CLICK_COOLDOWN = 5000; // milliseconds
```

### Add more button identifiers:
Add to the arrays:
```java
private static final String[] RECORD_BUTTON_TEXTS = {
    "Record",
    "Your custom text"
};
```

## Need Help?

If the service doesn't work:
1. Enable debug logging and check what the service sees
2. Dump the UI hierarchy to find the correct button identifiers
3. Update the identifiers in the service
4. Rebuild and reinstall

The service is designed to be flexible and handle various UI layouts!
