# Debugging Guide for Auto-Click Service

The updated service now has extensive debugging capabilities. Here's how to debug and fix issues:

## Features Added:

1. **Retry Logic**: Attempts to find and click the button 5 times with 2-second delays
2. **Multi-Window Search**: Searches all windows including minimized/bubble call windows
3. **Gesture Clicking**: Falls back to coordinate-based clicking if normal click fails
4. **Full UI Dump**: Dumps the entire UI hierarchy when it fails to find the button

## How to Debug:

### Step 1: Enable Logcat Filtering

In Android Studio:
1. Connect your Pixel 7 Pro
2. Open **Logcat** (View → Tool Windows → Logcat)
3. In the search box, enter: `tag:AutoClickRecordService`
4. Or use this filter: `AutoClickRecordService`

### Step 2: Test the Service

1. Make sure the service is enabled in Accessibility Settings
2. Make or receive a phone call
3. Watch the Logcat output

### Step 3: Analyze the Logs

Look for these key messages:

#### Success Messages:
```
I/AutoClickRecordService: Successfully clicked record button!
I/AutoClickRecordService: Clicked via ACTION_CLICK
```

#### Search Messages:
```
D/AutoClickRecordService: Attempting to click record button (attempt 1/5)
D/AutoClickRecordService: Searching active window...
D/AutoClickRecordService: Found 3 windows to search
D/AutoClickRecordService: Found record button: text='Record' id='...'
```

#### Failure Messages:
```
W/AutoClickRecordService: Failed to find record button after 5 attempts
D/AutoClickRecordService: ===== DUMPING ALL WINDOWS FOR DEBUGGING =====
```

### Step 4: Find the Correct Button

When the service fails, it will dump the ENTIRE UI hierarchy. Look for the record button in the dump:

```
D/AutoClickRecordService: Node: android.widget.Button text='Record' desc='Start recording' id='com.google.android.dialer:id/incall_record_button' clickable=true
```

Copy the following information:
- **text**: The button text (e.g., "Record")
- **desc**: Content description (e.g., "Start recording")
- **id**: Resource ID (e.g., "incall_record_button")

### Step 5: Update the Service

If the button identifiers are different, update these arrays in `AutoClickRecordService.java`:

```java
private static final String[] RECORD_BUTTON_TEXTS = {
    "Record",
    "YOUR_BUTTON_TEXT_HERE"  // Add what you found
};

private static final String[] RECORD_BUTTON_DESCRIPTIONS = {
    "Record",
    "YOUR_DESCRIPTION_HERE"  // Add what you found
};

private static final String[] RECORD_BUTTON_IDS = {
    "record",
    "YOUR_ID_NAME_HERE"  // Add just the last part (after the colon)
};
```

## Common Issues and Solutions:

### Issue 1: Button text is different
**Solution**: The Pixel Phone app might use different text. Check the UI dump and add the exact text to `RECORD_BUTTON_TEXTS`.

### Issue 2: Button appears in a bubble/minimized window
**Solution**: The updated service now searches ALL windows, including PIP/bubble windows. Check logs for "Found X windows to search".

### Issue 3: Button isn't immediately visible
**Solution**: The service now retries 5 times with 2-second delays, allowing the UI to fully load.

### Issue 4: ACTION_CLICK doesn't work
**Solution**: The service now falls back to gesture-based clicking using screen coordinates.

### Issue 5: No logs appearing
**Solution**:
- Make sure the service is enabled in Accessibility Settings
- Check that logcat filter is correct
- Try: `adb logcat | grep AutoClickRecordService`

## Advanced Debugging with ADB:

### Dump UI during a call:
```bash
# During a call, run this:
adb shell uiautomator dump

# Pull the dump file:
adb pull /sdcard/window_dump.xml

# Open window_dump.xml and search for "record" or "Record"
```

This XML file shows the EXACT UI structure including all button IDs, text, and descriptions.

### Watch live logs:
```bash
adb logcat -s AutoClickRecordService:*
```

### Clear logs and start fresh:
```bash
adb logcat -c
adb logcat -s AutoClickRecordService:*
```

## What the Service Does Now:

1. **Detects call window** (Window state changed event)
2. **Waits 1 second** for UI to stabilize
3. **Searches all windows** (including active, bubble, PIP)
4. **Tries multiple click methods**:
   - Direct ACTION_CLICK on button
   - ACTION_CLICK on parent node
   - Gesture click at button coordinates
5. **Retries up to 5 times** with 2-second delays
6. **Dumps full UI** if all attempts fail

## Next Steps if Still Not Working:

1. **Check the UI dump** in logcat after failed attempts
2. **Find the record button** in the dump
3. **Update the button identifiers** in AutoClickRecordService.java
4. **Rebuild and reinstall** the app
5. **Test again**

## Testing Without Actual Calls:

You can test the service by:
1. Opening the Phone app
2. Going to Settings → Calls → Call recording (if available)
3. The service will log what it sees

## Performance Notes:

- The service only monitors the Phone app package
- It uses minimal battery due to event-driven architecture
- Retries are spaced out to avoid excessive processing
- All windows are recycled properly to prevent memory leaks
