package kumars.nilesh.callrecorder;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.Context;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Accessibility Service that automatically clicks the record button
 * when a call is connected on Google Pixel devices.
 * Enhanced version with retry logic and better window handling.
 */
public class AutoClickRecordService extends AccessibilityService {

    private static final String TAG = "AutoClickRecordService";
    private static final String PHONE_PACKAGE = "com.google.android.dialer";

    // Possible text labels for the record button
    // Based on Pixel 7 Pro: "Call Recording" with subtitle "Record your call"
    private static final String[] RECORD_BUTTON_TEXTS = {
        "Call Recording",           // Main text on Pixel
        "Record your call",         // Subtitle text on Pixel
        "Record",
        "Start recording",
        "record",
        "Record call",
        "Start",
        "record call"
    };

    // Possible content descriptions for the record button
    private static final String[] RECORD_BUTTON_DESCRIPTIONS = {
        "Call Recording",
        "Record your call",
        "Call Recording Record your call",  // Full text combined
        "Record",
        "Start recording",
        "record",
        "Record call",
        "Record button",
        "Start call recording"
    };

    // Possible resource IDs for the record button
    private static final String[] RECORD_BUTTON_IDS = {
        "record",
        "record_button",
        "btn_record",
        "recording_button",
        "start_record",
        "incall_record"
    };

    private boolean hasClickedRecord = false;
    private boolean hasClickedCallAssist = false;
    private long lastClickTime = 0;
    private String currentCallId = null; // Track current call to detect new calls
    private static final long SAME_CALL_COOLDOWN = 3000; // 3 seconds for same call (prevent double-click)
    private static final int MAX_RETRIES = 5;
    private int retryCount = 0;
    private Handler handler = new Handler(Looper.getMainLooper());

    // Call Assist button identifiers
    private static final String[] CALL_ASSIST_TEXTS = {
        "Call Assist",
        "Call assist",
        "call assist"
    };

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) {
            return;
        }

        String packageName = event.getPackageName() != null ? event.getPackageName().toString() : "";

        // Only process events from the Phone app
        if (!packageName.equals(PHONE_PACKAGE)) {
            return;
        }

        int eventType = event.getEventType();

        // Log the event for debugging
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        Log.d(TAG, "Event type: " + AccessibilityEvent.eventTypeToString(eventType) +
                   " from package: " + packageName);

        // Dump state for window state changes (most important)
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            dumpServiceState();
        }

        // Reset flag when window state changes (new call started)
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            Log.d(TAG, "========================================");
            Log.d(TAG, "Window state changed event received");
            Log.d(TAG, "Current state - hasClickedRecord: " + hasClickedRecord + ", hasClickedCallAssist: " + hasClickedCallAssist);
            Log.d(TAG, "Current call ID: " + currentCallId);

            // IMPORTANT: Only proceed if there's actually an active call
            // Check after a delay to let the UI load
            handler.postDelayed(() -> {
                Log.d(TAG, "Delayed check executing (500ms after window change)...");

                // Check screen and lock state
                checkScreenState();

                // Check for overlays that might block access
                checkForOverlays();

                if (isCallActive()) {
                    Log.i(TAG, "✅ Active call detected!");

                    // Generate call ID to detect if this is a NEW call
                    String newCallId = generateCallId();
                    Log.d(TAG, "New call ID: " + newCallId);

                    // Check if this is a NEW call (different from last one)
                    boolean isNewCall = !newCallId.equals(currentCallId);

                    if (isNewCall) {
                        Log.i(TAG, "🆕 NEW CALL DETECTED - Resetting all state");
                        currentCallId = newCallId;
                        hasClickedRecord = false;
                        hasClickedCallAssist = false;
                        retryCount = 0;
                        lastClickTime = 0; // Clear cooldown for new call

                        Log.i(TAG, "Starting Call Assist click attempts for new call...");
                        attemptToClickCallAssist();
                    } else {
                        Log.d(TAG, "♻️ SAME CALL - Checking if we've already clicked");

                        // Same call - check if we've already clicked
                        if (hasClickedRecord && hasClickedCallAssist) {
                            Log.d(TAG, "Already clicked for this call - skipping");
                            return;
                        }

                        // Check short cooldown to prevent rapid double-clicks
                        long currentTime = System.currentTimeMillis();
                        long timeSinceLastClick = currentTime - lastClickTime;

                        if (timeSinceLastClick < SAME_CALL_COOLDOWN) {
                            Log.d(TAG, "⏸️ Short cooldown active: " + (SAME_CALL_COOLDOWN - timeSinceLastClick) + "ms remaining (prevents double-click)");
                            return;
                        }

                        Log.i(TAG, "Attempting auto-click for same call (might have failed before)...");
                        attemptToClickCallAssist();
                    }
                } else {
                    Log.d(TAG, "No active call detected, ignoring this window change");

                    // No active call - clear call ID
                    if (currentCallId != null) {
                        Log.d(TAG, "Call ended - clearing call ID");
                        currentCallId = null;
                    }
                }
            }, 500);
        }

        // Also handle window content changes (for cases where window state doesn't change)
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            // Only trigger if we haven't clicked yet and there's an active call
            if (!hasClickedRecord && !hasClickedCallAssist) {
                // Occasionally check if this is an active call (but not too often)
                if (Math.random() < 0.1) { // 10% of content changes
                    Log.d(TAG, "Content changed - checking if active call needs auto-click");
                    if (isCallActive()) {
                        String newCallId = generateCallId();
                        boolean isNewCall = !newCallId.equals(currentCallId);

                        if (isNewCall || currentCallId == null) {
                            Log.i(TAG, "New call found via content change - starting auto-click");
                            currentCallId = newCallId;
                            hasClickedRecord = false;
                            hasClickedCallAssist = false;
                            retryCount = 0;
                            lastClickTime = 0;
                            attemptToClickCallAssist();
                        }
                    }
                }
            }
        }
    }

    /**
     * Check for overlay apps (YouTube PiP, Facebook Messenger bubbles, etc.)
     * that might block access to the Phone app UI
     */
    private void checkForOverlays() {
        AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
        if (activeRoot != null) {
            String activePackage = activeRoot.getPackageName() != null ? activeRoot.getPackageName().toString() : "";

            if (!activePackage.isEmpty() && !activePackage.equals(PHONE_PACKAGE)) {
                Log.w(TAG, "⚠️ OVERLAY DETECTED: Active window is '" + activePackage + "', not Phone app");

                // Common overlay apps
                if (activePackage.contains("youtube")) {
                    Log.w(TAG, "⚠️ YouTube floating window is active - This may block auto-click");
                } else if (activePackage.contains("facebook") || activePackage.contains("messenger")) {
                    Log.w(TAG, "⚠️ Facebook/Messenger bubble is active - This may block auto-click");
                } else if (activePackage.contains("chrome") || activePackage.contains("browser")) {
                    Log.w(TAG, "⚠️ Browser window is active - This may block auto-click");
                } else {
                    Log.w(TAG, "⚠️ An overlay app is active - This may block auto-click");
                }

                Log.i(TAG, "📱 Service will search for Phone app in background windows");
                Log.i(TAG, "💡 TIP: Close floating apps during calls for best reliability");
            } else {
                Log.d(TAG, "✅ No overlays detected - Phone app is active window");
            }

            activeRoot.recycle();
        }
    }

    /**
     * Checks and logs the screen and lock state
     */
    private void checkScreenState() {
        PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        KeyguardManager keyguardManager = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);

        if (powerManager != null) {
            boolean isScreenOn = powerManager.isInteractive();
            Log.d(TAG, "Screen state: " + (isScreenOn ? "ON" : "OFF"));

            if (!isScreenOn) {
                Log.w(TAG, "Screen is OFF - Service may not be able to interact with UI");
                Log.w(TAG, "The screen typically turns on automatically for incoming calls");
            }
        }

        if (keyguardManager != null) {
            boolean isLocked = keyguardManager.isKeyguardLocked();
            boolean isSecure = keyguardManager.isKeyguardSecure();

            Log.d(TAG, "Lock state: " + (isLocked ? "LOCKED" : "UNLOCKED"));

            if (isLocked) {
                Log.w(TAG, "Screen is LOCKED");
                if (isSecure) {
                    Log.w(TAG, "Device has SECURE lock (PIN/password/pattern)");
                    Log.w(TAG, "Accessibility services may have LIMITED access on secure lock screens");
                    Log.w(TAG, "If auto-click fails, you may need to unlock the phone during the call");
                } else {
                    Log.i(TAG, "Device has simple lock (swipe) - Service should work normally");
                }
            } else {
                Log.i(TAG, "Screen is unlocked - Service should work normally");
            }
        }
    }

    /**
     * Checks if there's actually an active call in progress
     * This prevents the service from triggering when just browsing the Phone app
     */
    private boolean isCallActive() {
        Log.d(TAG, "--- Checking if call is active ---");

        AccessibilityNodeInfo rootNode = getRootInActiveWindow();
        if (rootNode == null) {
            Log.w(TAG, "Cannot check call status - rootNode is null");
            return false;
        }

        String rootPackage = rootNode.getPackageName() != null ? rootNode.getPackageName().toString() : "";
        Log.d(TAG, "Root window package: " + rootPackage);

        boolean hasCallUI = checkForCallUI(rootNode);
        rootNode.recycle();

        Log.d(TAG, "Call active check result: " + hasCallUI);
        Log.d(TAG, "--- End call check ---");

        return hasCallUI;
    }

    /**
     * Recursively checks for UI elements that only appear during active calls
     */
    private boolean checkForCallUI(AccessibilityNodeInfo node) {
        if (node == null) {
            return false;
        }

        // IMPORTANT: Check that we're NOT on the incoming call alert screen
        CharSequence text = node.getText();
        CharSequence contentDesc = node.getContentDescription();

        // If we see "Answer" or "Decline" buttons, the call hasn't been answered yet
        if (contentDesc != null) {
            String desc = contentDesc.toString().toLowerCase();
            if (desc.contains("answer call") || desc.contains("answer") ||
                desc.contains("decline call") || desc.contains("decline")) {
                Log.d(TAG, "Found incoming call alert (Answer/Decline) - Call NOT connected yet");
                return false; // NOT an active call yet
            }
        }

        if (text != null) {
            String textStr = text.toString().toLowerCase();
            if (textStr.equals("answer") || textStr.equals("decline")) {
                Log.d(TAG, "Found incoming call alert buttons - Call NOT connected yet");
                return false; // NOT an active call yet
            }
        }

        // Check for call timer/chronometer (most reliable indicator of CONNECTED call)
        String viewId = node.getViewIdResourceName();
        if (viewId != null && viewId.contains("chronometer")) {
            // Chronometer shows time like "00:05" or "01:23"
            if (text != null && text.toString().matches("\\d{2}:\\d{2}")) {
                Log.d(TAG, "Found call chronometer: " + text + " - Call is CONNECTED and active!");
                return true;
            }
        }

        // Check for "End call" button (another reliable indicator of CONNECTED call)
        if (contentDesc != null) {
            String desc = contentDesc.toString().toLowerCase();
            if (desc.contains("end call") || desc.equals("end")) {
                Log.d(TAG, "Found 'End call' button - Call is CONNECTED and active!");
                return true;
            }
        }

        // Check for call-related IDs (only present after call connects)
        if (viewId != null) {
            String id = viewId.toLowerCase();
            if (id.contains("incall_main_buttons") ||
                id.contains("end_call_fab") ||
                id.contains("contact_grid_chronometer")) {
                Log.d(TAG, "Found in-call UI element: " + viewId + " - Call is CONNECTED and active!");
                return true;
            }
        }

        // Search through child nodes
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                boolean found = checkForCallUI(child);
                child.recycle();
                if (found) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Attempts to find and click the Call Assist button first
     */
    private void attemptToClickCallAssist() {
        if (hasClickedCallAssist || retryCount >= MAX_RETRIES) {
            return;
        }

        Log.d(TAG, "Attempting to click Call Assist button (attempt " + (retryCount + 1) + "/" + MAX_RETRIES + ")");

        // Check if we can access the UI
        if (getRootInActiveWindow() == null) {
            Log.w(TAG, "Cannot access UI - screen may be locked or off");
            retryCount++;
            if (retryCount < MAX_RETRIES) {
                // Retry after longer delay if screen might be locked
                handler.postDelayed(this::attemptToClickCallAssist, 2000);
                Log.d(TAG, "Will retry after screen is unlocked...");
            }
            return;
        }

        boolean clicked = searchAllWindowsForCallAssist();

        if (clicked) {
            hasClickedCallAssist = true;
            retryCount = 0; // Reset for record button attempts
            Log.i(TAG, "Successfully clicked Call Assist button! Waiting for menu to expand...");

            // Wait for menu to expand, then look for record button
            handler.postDelayed(this::attemptToClickRecord, 1500);
        } else {
            retryCount++;
            if (retryCount < MAX_RETRIES) {
                // Check if screen is locked and adjust retry delay
                KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
                long retryDelay = (km != null && km.isKeyguardLocked()) ? 2000 : 1000;

                handler.postDelayed(this::attemptToClickCallAssist, retryDelay);
                Log.d(TAG, "Call Assist button not found, will retry in " + retryDelay + "ms...");
            } else {
                Log.w(TAG, "Failed to find Call Assist button after " + MAX_RETRIES + " attempts");

                // Check if this might be due to lock screen
                KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
                if (km != null && km.isKeyguardLocked()) {
                    Log.e(TAG, "Screen is still LOCKED - This may be why the service couldn't click buttons");
                    Log.e(TAG, "Please unlock your phone during calls for auto-click to work on Pixel devices with secure lock");
                }

                dumpAllWindowHierarchy(); // Dump for debugging
            }
        }
    }

    /**
     * Attempts to find and click the record button, with retry logic
     */
    private void attemptToClickRecord() {
        if (hasClickedRecord || retryCount >= MAX_RETRIES) {
            return;
        }

        Log.d(TAG, "Attempting to click record button (attempt " + (retryCount + 1) + "/" + MAX_RETRIES + ")");

        boolean clicked = searchAllWindowsForRecordButton();

        if (clicked) {
            hasClickedRecord = true;
            lastClickTime = System.currentTimeMillis();
            Log.i(TAG, "Successfully clicked record button!");
        } else {
            retryCount++;
            if (retryCount < MAX_RETRIES) {
                // Retry after 1 second
                handler.postDelayed(this::attemptToClickRecord, 1000);
                Log.d(TAG, "Record button not found, will retry...");
            } else {
                Log.w(TAG, "Failed to find record button after " + MAX_RETRIES + " attempts");
                dumpAllWindowHierarchy(); // Dump for debugging
            }
        }
    }

    /**
     * Searches all windows for the Call Assist button
     * ENHANCED: Prioritizes Phone app windows and ignores overlay apps
     */
    private boolean searchAllWindowsForCallAssist() {
        Log.d(TAG, "=== Starting Call Assist button search ===");

        // STRATEGY 1: Try active window FIRST if it's the Phone app (most common case)
        AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
        if (activeRoot != null) {
            String activePackage = activeRoot.getPackageName() != null ? activeRoot.getPackageName().toString() : "";
            Log.d(TAG, "Active window package: " + activePackage);

            if (activePackage.equals(PHONE_PACKAGE) || isPhoneAppWindow(activeRoot)) {
                Log.i(TAG, "✅ Active window IS Phone app - searching for Call Assist here first");
                boolean clicked = findAndClickCallAssist(activeRoot);
                activeRoot.recycle();
                if (clicked) {
                    Log.i(TAG, "✅ SUCCESS: Found and clicked Call Assist in active Phone app window");
                    return true;
                }
                Log.d(TAG, "Call Assist not found in active window, continuing search...");
            } else {
                Log.w(TAG, "⚠️ Active window is NOT Phone app - searching background windows");
                activeRoot.recycle();
            }
        }

        // STRATEGY 2: Search ALL windows for Phone app windows
        List<AccessibilityWindowInfo> windows = getWindows();
        Log.d(TAG, "Searching " + windows.size() + " total windows for Call Assist");

        for (int i = 0; i < windows.size(); i++) {
            AccessibilityWindowInfo window = windows.get(i);
            if (window.getRoot() != null) {
                AccessibilityNodeInfo root = window.getRoot();
                String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "";

                if (pkg.equals(PHONE_PACKAGE) || isPhoneAppWindow(root)) {
                    Log.i(TAG, "✅ Found Phone app window " + i + " - searching for Call Assist...");

                    boolean clicked = findAndClickCallAssist(root);
                    root.recycle();
                    if (clicked) {
                        Log.i(TAG, "✅ SUCCESS: Found and clicked Call Assist in window " + i);
                        return true;
                    }
                } else {
                    root.recycle();
                }
            }
        }

        // STRATEGY 3: Last resort - try active window again
        Log.w(TAG, "⚠️ Could not find Call Assist in any Phone app window");
        activeRoot = getRootInActiveWindow();
        if (activeRoot != null) {
            boolean clicked = findAndClickCallAssist(activeRoot);
            activeRoot.recycle();
            if (clicked) {
                Log.i(TAG, "✅ SUCCESS: Found Call Assist in active window (last resort)");
                return true;
            }
        }

        Log.e(TAG, "❌ FAILED: Could not find Call Assist in any window");
        logPossibleOverlayBlocking(windows);

        return false;
    }

    /**
     * Recursively searches for and clicks the Call Assist button
     */
    private boolean findAndClickCallAssist(AccessibilityNodeInfo node) {
        if (node == null) {
            return false;
        }

        // Check if this node is the Call Assist button/text
        if (isCallAssistButton(node)) {
            Log.d(TAG, "Found Call Assist: " + getNodeDescription(node));

            // Try clicking the node directly if it's clickable
            if (node.isClickable()) {
                boolean success = node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                if (success) {
                    Log.i(TAG, "Clicked Call Assist via ACTION_CLICK");
                    return true;
                }
            }

            // Try clicking parent if node itself isn't clickable
            AccessibilityNodeInfo parent = node.getParent();
            if (parent != null && parent.isClickable()) {
                Log.d(TAG, "Trying to click Call Assist parent node");
                boolean success = parent.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                parent.recycle();
                if (success) {
                    Log.i(TAG, "Clicked Call Assist parent via ACTION_CLICK");
                    return true;
                }
            }

            // Try gesture-based click as fallback
            if (parent != null) {
                Rect bounds = new Rect();
                parent.getBoundsInScreen(bounds);
                parent.recycle();
                if (!bounds.isEmpty()) {
                    Log.d(TAG, "Trying gesture click on Call Assist at bounds: " + bounds);
                    return performGestureClick(bounds.centerX(), bounds.centerY());
                }
            }
        }

        // Search through child nodes
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                boolean clicked = findAndClickCallAssist(child);
                child.recycle();
                if (clicked) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Checks if a node matches the Call Assist button using SMART MATCHING
     * Handles variations like "Call Assist", "Assist", "Call Help", etc.
     */
    private boolean isCallAssistButton(AccessibilityNodeInfo node) {
        if (node == null) {
            return false;
        }

        CharSequence text = node.getText();
        CharSequence contentDesc = node.getContentDescription();
        String viewId = node.getViewIdResourceName();

        String combinedText = "";
        if (text != null) combinedText += text.toString() + " ";
        if (contentDesc != null) combinedText += contentDesc.toString() + " ";
        if (viewId != null) combinedText += viewId + " ";

        combinedText = combinedText.toLowerCase();

        // Smart matching: Look for "assist" keyword with call-related terms
        // This handles: "Call Assist", "Assist", "Phone Assist", "Calling Assist", etc.

        boolean hasAssist = combinedText.contains("assist") ||
                           combinedText.contains("help") ||
                           combinedText.contains("support");

        boolean hasCallContext = combinedText.contains("call") ||
                                combinedText.contains("phone") ||
                                combinedText.contains("incall") ||
                                combinedText.contains("voice");

        // Match if has "assist" (or similar) AND call context
        // OR exact match for known variations
        if ((hasAssist && hasCallContext) ||
            combinedText.contains("call assist") ||
            combinedText.trim().equals("assist")) {

            Log.i(TAG, "Smart match for Call Assist button!");
            Log.d(TAG, "  Text: '" + (text != null ? text : "") + "'");
            Log.d(TAG, "  Desc: '" + (contentDesc != null ? contentDesc : "") + "'");
            Log.d(TAG, "  HasAssist: " + hasAssist + ", HasCallContext: " + hasCallContext);
            return true;
        }

        return false;
    }

    /**
     * Searches all windows (including PIP/bubble) for the record button
     * ENHANCED: Prioritizes Phone app windows and ignores overlay apps like YouTube
     */
    private boolean searchAllWindowsForRecordButton() {
        Log.d(TAG, "=== Starting record button search ===");

        // STRATEGY 1: Try active window FIRST if it's the Phone app (most common case)
        AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
        if (activeRoot != null) {
            String activePackage = activeRoot.getPackageName() != null ? activeRoot.getPackageName().toString() : "";
            Log.d(TAG, "Active window package: " + activePackage);

            if (activePackage.equals(PHONE_PACKAGE) || isPhoneAppWindow(activeRoot)) {
                Log.i(TAG, "✅ Active window IS Phone app - searching here first (normal case)");
                boolean clicked = findAndClickRecordButton(activeRoot);
                activeRoot.recycle();
                if (clicked) {
                    Log.i(TAG, "✅ SUCCESS: Found and clicked in active Phone app window");
                    return true;
                }
                Log.d(TAG, "Button not found in active window, continuing search...");
            } else {
                Log.w(TAG, "⚠️ Active window is NOT Phone app (it's " + activePackage + ")");
                Log.w(TAG, "⚠️ This suggests an overlay app is active - will search background windows");
                activeRoot.recycle();
            }
        } else {
            Log.w(TAG, "⚠️ Could not get active window root");
        }

        // STRATEGY 2: Search ALL windows for Phone app windows
        List<AccessibilityWindowInfo> windows = getWindows();
        Log.d(TAG, "Searching " + windows.size() + " total windows for Phone app");

        for (int i = 0; i < windows.size(); i++) {
            AccessibilityWindowInfo window = windows.get(i);
            if (window.getRoot() != null) {
                AccessibilityNodeInfo root = window.getRoot();
                String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "";

                Log.d(TAG, "Window " + i + ": title='" + window.getTitle() + "' package='" + pkg + "' type=" + window.getType());

                // Check if this window belongs to the Phone app
                if (pkg.equals(PHONE_PACKAGE) || isPhoneAppWindow(root)) {
                    Log.i(TAG, "✅ Found Phone app window " + i + " - searching...");

                    boolean clicked = findAndClickRecordButton(root);
                    root.recycle();
                    if (clicked) {
                        Log.i(TAG, "✅ SUCCESS: Found and clicked in Phone app window " + i);
                        return true;
                    }
                    Log.d(TAG, "Button not found in this Phone app window, trying next...");
                } else {
                    Log.d(TAG, "Skipping non-Phone window " + i);
                    root.recycle();
                }
            }
        }

        // STRATEGY 3: Last resort - try active window again even if not Phone app
        Log.w(TAG, "⚠️ Could not find button in any Phone app window");
        Log.d(TAG, "Trying active window as last resort...");

        activeRoot = getRootInActiveWindow();
        if (activeRoot != null) {
            boolean clicked = findAndClickRecordButton(activeRoot);
            activeRoot.recycle();
            if (clicked) {
                Log.i(TAG, "✅ SUCCESS: Found button in active window (last resort)");
                return true;
            }
        }

        // Log detailed failure info
        Log.e(TAG, "❌ FAILED: Could not find record button in any window");
        logPossibleOverlayBlocking(windows);

        return false;
    }

    /**
     * Check if a window belongs to the Phone app
     * ENHANCED: More thorough checking to avoid false negatives
     */
    private boolean isPhoneAppWindow(AccessibilityNodeInfo root) {
        if (root == null) {
            return false;
        }

        // Check 1: Root package name
        String packageName = root.getPackageName() != null ? root.getPackageName().toString() : "";
        if (packageName.equals(PHONE_PACKAGE)) {
            Log.d(TAG, "✓ Phone app identified by root package name");
            return true;
        }

        // Check 2: Look for Phone app UI elements (call timer, end call button, etc.)
        boolean hasPhoneUI = hasPhoneAppUIElements(root);
        if (hasPhoneUI) {
            Log.d(TAG, "✓ Phone app identified by UI elements (chronometer, end call, etc.)");
            return true;
        }

        // Check 3: Deep search through children for package name
        boolean hasPhonePackage = searchForPhonePackage(root, 0, 3); // Max depth 3
        if (hasPhonePackage) {
            Log.d(TAG, "✓ Phone app identified by child package name");
            return true;
        }

        Log.d(TAG, "✗ Not a Phone app window (package: " + packageName + ")");
        return false;
    }

    /**
     * Check if window has Phone app UI elements
     */
    private boolean hasPhoneAppUIElements(AccessibilityNodeInfo node) {
        if (node == null) {
            return false;
        }

        // Look for elements that only exist in Phone app
        String viewId = node.getViewIdResourceName();
        if (viewId != null && viewId.contains("com.google.android.dialer")) {
            return true;
        }

        CharSequence contentDesc = node.getContentDescription();
        if (contentDesc != null) {
            String desc = contentDesc.toString().toLowerCase();
            if (desc.contains("end call") || desc.contains("call assist")) {
                return true;
            }
        }

        // Recursively check children
        int childCount = node.getChildCount();
        for (int i = 0; i < Math.min(childCount, 10); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                boolean found = hasPhoneAppUIElements(child);
                child.recycle();
                if (found) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Recursively search for Phone app package name
     */
    private boolean searchForPhonePackage(AccessibilityNodeInfo node, int depth, int maxDepth) {
        if (node == null || depth > maxDepth) {
            return false;
        }

        String packageName = node.getPackageName() != null ? node.getPackageName().toString() : "";
        if (packageName.equals(PHONE_PACKAGE)) {
            return true;
        }

        // Search children
        int childCount = node.getChildCount();
        for (int i = 0; i < Math.min(childCount, 10); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                boolean found = searchForPhonePackage(child, depth + 1, maxDepth);
                child.recycle();
                if (found) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Log when overlays might be blocking access to Phone app
     */
    private void logPossibleOverlayBlocking(List<AccessibilityWindowInfo> windows) {
        Log.w(TAG, "=== POSSIBLE OVERLAY BLOCKING DETECTED ===");

        AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
        if (activeRoot != null) {
            String activePackage = activeRoot.getPackageName() != null ? activeRoot.getPackageName().toString() : "unknown";
            Log.w(TAG, "Active window package: " + activePackage);

            if (!activePackage.equals(PHONE_PACKAGE)) {
                Log.e(TAG, "OVERLAY DETECTED: Active window is '" + activePackage + "', NOT Phone app!");
                Log.e(TAG, "This is likely a floating/PiP window (YouTube, etc.) blocking access");
                Log.e(TAG, "Solution: Close floating apps during calls, or lock/unlock screen to refresh windows");
            }
            activeRoot.recycle();
        }

        // List all windows
        Log.w(TAG, "All windows:");
        for (int i = 0; i < windows.size(); i++) {
            AccessibilityWindowInfo window = windows.get(i);
            if (window.getRoot() != null) {
                AccessibilityNodeInfo root = window.getRoot();
                String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "unknown";
                Log.w(TAG, "  Window " + i + ": " + window.getTitle() + " (package: " + pkg + ", type: " + window.getType() + ")");
                root.recycle();
            }
        }

        Log.w(TAG, "=== END OVERLAY DETECTION ===");
    }

    /**
     * Dumps the entire window hierarchy for debugging
     */
    private void dumpAllWindowHierarchy() {
        Log.d(TAG, "===== DUMPING ALL WINDOWS FOR DEBUGGING =====");

        AccessibilityNodeInfo rootNode = getRootInActiveWindow();
        if (rootNode != null) {
            Log.d(TAG, "--- Active Window ---");
            dumpNodeHierarchy(rootNode, 0);
            rootNode.recycle();
        }

        List<AccessibilityWindowInfo> windows = getWindows();
        for (int i = 0; i < windows.size(); i++) {
            AccessibilityWindowInfo window = windows.get(i);
            if (window.getRoot() != null) {
                Log.d(TAG, "--- Window " + i + ": " + window.getTitle() + " ---");
                dumpNodeHierarchy(window.getRoot(), 0);
                window.getRoot().recycle();
            }
        }

        Log.d(TAG, "===== END DUMP =====");
    }

    /**
     * Recursively dumps node information for debugging
     */
    private void dumpNodeHierarchy(AccessibilityNodeInfo node, int depth) {
        if (node == null) {
            return;
        }

        String indent = new String(new char[depth * 2]).replace('\0', ' ');
        String nodeInfo = indent + "Node: " + node.getClassName();

        if (node.getText() != null) {
            nodeInfo += " text='" + node.getText() + "'";
        }
        if (node.getContentDescription() != null) {
            nodeInfo += " desc='" + node.getContentDescription() + "'";
        }
        if (node.getViewIdResourceName() != null) {
            nodeInfo += " id='" + node.getViewIdResourceName() + "'";
        }
        nodeInfo += " clickable=" + node.isClickable();

        Log.d(TAG, nodeInfo);

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                dumpNodeHierarchy(child, depth + 1);
                child.recycle();
            }
        }
    }

    /**
     * Recursively searches for and clicks the record button
     */
    private boolean findAndClickRecordButton(AccessibilityNodeInfo node) {
        if (node == null) {
            return false;
        }

        // Check if this node is the record button
        if (isRecordButton(node)) {
            Log.d(TAG, "Found record button: " + getNodeDescription(node));

            // Try clicking the node directly if it's clickable
            if (node.isClickable()) {
                boolean success = node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                if (success) {
                    Log.i(TAG, "Clicked via ACTION_CLICK");
                    return true;
                }
            }

            // Try clicking parent if node itself isn't clickable
            AccessibilityNodeInfo parent = node.getParent();
            if (parent != null && parent.isClickable()) {
                Log.d(TAG, "Trying to click parent node");
                boolean success = parent.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                parent.recycle();
                if (success) {
                    Log.i(TAG, "Clicked parent via ACTION_CLICK");
                    return true;
                }
            }

            // Try gesture-based click as fallback
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            if (!bounds.isEmpty()) {
                Log.d(TAG, "Trying gesture click at bounds: " + bounds);
                return performGestureClick(bounds.centerX(), bounds.centerY());
            }
        }

        // Search through child nodes
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                boolean clicked = findAndClickRecordButton(child);
                child.recycle();
                if (clicked) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Performs a gesture-based click at the specified coordinates
     */
    private boolean performGestureClick(int x, int y) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.N) {
            return false;
        }

        Path clickPath = new Path();
        clickPath.moveTo(x, y);

        GestureDescription.StrokeDescription strokeDescription =
                new GestureDescription.StrokeDescription(clickPath, 0, 100);

        GestureDescription.Builder gestureBuilder = new GestureDescription.Builder();
        gestureBuilder.addStroke(strokeDescription);

        boolean dispatched = dispatchGesture(gestureBuilder.build(), new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription gestureDescription) {
                super.onCompleted(gestureDescription);
                Log.i(TAG, "Gesture click completed at (" + x + ", " + y + ")");
            }

            @Override
            public void onCancelled(GestureDescription gestureDescription) {
                super.onCancelled(gestureDescription);
                Log.w(TAG, "Gesture click cancelled");
            }
        }, null);

        Log.d(TAG, "Gesture dispatched: " + dispatched);
        return dispatched;
    }

    /**
     * Checks if a node matches the record button criteria using SMART MATCHING
     * This is future-proof and adapts to UI changes!
     */
    private boolean isRecordButton(AccessibilityNodeInfo node) {
        // Use the smart matcher - it handles:
        // - Word order changes ("Call Recording" = "Recording Call")
        // - Variations ("Record", "Recording", "Recorded")
        // - Future UI changes (always looks for "record" keyword)
        // - Scoring (picks best match)

        int matchScore = SmartButtonMatcher.getMatchScore(node);

        if (matchScore > 0) {
            Log.i(TAG, "Smart match found! Score: " + matchScore + "/100");
            Log.i(TAG, SmartButtonMatcher.getMatchExplanation(node));
            return true;
        }

        return false;
    }

    /**
     * OLD LEGACY MATCHING (kept as fallback, but smart matching should handle everything)
     * You can remove this method if smart matching works well
     */
    private boolean isRecordButtonLegacy(AccessibilityNodeInfo node) {
        // Check text
        CharSequence text = node.getText();
        if (text != null) {
            String textStr = text.toString();
            for (String recordText : RECORD_BUTTON_TEXTS) {
                // Exact match
                if (textStr.equalsIgnoreCase(recordText)) {
                    Log.d(TAG, "Legacy matched exact text: " + textStr);
                    return true;
                }
                // Partial match for multi-line items
                if (textStr.toLowerCase().contains(recordText.toLowerCase()) && recordText.length() > 4) {
                    Log.d(TAG, "Legacy matched partial text: " + textStr + " (contains: " + recordText + ")");
                    return true;
                }
            }
        }

        // Check content description
        CharSequence contentDesc = node.getContentDescription();
        if (contentDesc != null) {
            String descStr = contentDesc.toString();
            for (String recordDesc : RECORD_BUTTON_DESCRIPTIONS) {
                if (descStr.toLowerCase().contains(recordDesc.toLowerCase())) {
                    Log.d(TAG, "Legacy matched content description: " + descStr);
                    return true;
                }
            }
        }

        // Check view ID
        String viewId = node.getViewIdResourceName();
        if (viewId != null) {
            String idName = viewId.toLowerCase();
            for (String recordId : RECORD_BUTTON_IDS) {
                if (idName.contains(recordId)) {
                    Log.d(TAG, "Legacy matched view ID: " + viewId);
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Gets a description of the node for logging
     */
    private String getNodeDescription(AccessibilityNodeInfo node) {
        StringBuilder desc = new StringBuilder();

        if (node.getText() != null) {
            desc.append("text='").append(node.getText()).append("' ");
        }
        if (node.getContentDescription() != null) {
            desc.append("desc='").append(node.getContentDescription()).append("' ");
        }
        if (node.getViewIdResourceName() != null) {
            desc.append("id='").append(node.getViewIdResourceName()).append("'");
        }

        return desc.toString();
    }

    @Override
    public void onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted");
    }

    /**
     * Generate a unique ID for the current call
     * Used to detect when a NEW call starts vs same call continuing
     */
    private String generateCallId() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            return "unknown_" + System.currentTimeMillis();
        }

        StringBuilder callId = new StringBuilder();

        // Get contact name/number from call screen
        String contactInfo = extractContactInfo(root);
        if (contactInfo != null && !contactInfo.isEmpty()) {
            callId.append(contactInfo);
        }

        // Get call timer (if call is ongoing, timer will be different each second)
        // We'll use just the fact that there IS a timer, not its value
        boolean hasTimer = hasCallTimer(root);
        if (hasTimer) {
            callId.append("_active");
        }

        root.recycle();

        // If we couldn't get anything, use timestamp (each call will be unique)
        if (callId.length() == 0) {
            callId.append("call_").append(System.currentTimeMillis() / 10000); // Round to 10 seconds
        }

        return callId.toString();
    }

    /**
     * Extract contact name or number from call screen
     */
    private String extractContactInfo(AccessibilityNodeInfo node) {
        if (node == null) {
            return null;
        }

        // Look for contact name (usually in the middle of screen)
        String viewId = node.getViewIdResourceName();
        if (viewId != null && (viewId.contains("contact_grid_middle") || viewId.contains("contactgridperson_name"))) {
            CharSequence text = node.getText();
            if (text != null && text.length() > 0) {
                return text.toString();
            }
        }

        // Search children
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                String contact = extractContactInfo(child);
                child.recycle();
                if (contact != null) {
                    return contact;
                }
            }
        }

        return null;
    }

    /**
     * Check if call timer exists (indicates active call)
     */
    private boolean hasCallTimer(AccessibilityNodeInfo node) {
        if (node == null) {
            return false;
        }

        String viewId = node.getViewIdResourceName();
        if (viewId != null && viewId.contains("chronometer")) {
            CharSequence text = node.getText();
            if (text != null && text.toString().matches("\\d{2}:\\d{2}")) {
                return true;
            }
        }

        // Search children
        for (int i = 0; i < Math.min(node.getChildCount(), 10); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                boolean found = hasCallTimer(child);
                child.recycle();
                if (found) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Diagnostic method to dump current service state
     */
    private void dumpServiceState() {
        Log.d(TAG, "╔════════════════════════════════════════╗");
        Log.d(TAG, "║     SERVICE STATE DIAGNOSTIC           ║");
        Log.d(TAG, "╠════════════════════════════════════════╣");
        Log.d(TAG, "║ currentCallId: " + (currentCallId != null ? currentCallId : "null"));
        Log.d(TAG, "║ hasClickedRecord: " + hasClickedRecord);
        Log.d(TAG, "║ hasClickedCallAssist: " + hasClickedCallAssist);
        Log.d(TAG, "║ retryCount: " + retryCount);
        Log.d(TAG, "║ lastClickTime: " + lastClickTime);
        Log.d(TAG, "║ timeSinceLastClick: " + (System.currentTimeMillis() - lastClickTime) + "ms");
        Log.d(TAG, "║ shortCooldownRemaining: " + Math.max(0, SAME_CALL_COOLDOWN - (System.currentTimeMillis() - lastClickTime)) + "ms");

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null) {
            String pkg = root.getPackageName() != null ? root.getPackageName().toString() : "null";
            Log.d(TAG, "║ activeWindow: " + pkg);
            root.recycle();
        } else {
            Log.d(TAG, "║ activeWindow: null");
        }

        Log.d(TAG, "╚════════════════════════════════════════╝");
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();

        AccessibilityServiceInfo info = new AccessibilityServiceInfo();

        // Only monitor the Phone app
        info.packageNames = new String[]{PHONE_PACKAGE};

        // Monitor window state changes and window content changes
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED |
                         AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED |
                         AccessibilityEvent.TYPE_WINDOWS_CHANGED |
                         AccessibilityEvent.TYPE_VIEW_CLICKED;

        // Get all window content
        info.flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS |
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;

        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.notificationTimeout = 100;

        setServiceInfo(info);

        Log.i(TAG, "AutoClickRecordService connected and configured with gesture support");
    }
}
