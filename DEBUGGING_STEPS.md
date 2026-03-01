# Debugging Steps - "Worked Once, Then Stopped"

## The Problem

You reported: **Worked first time after changes, then stopped working on subsequent calls**

This is a **critical clue** that suggests:
1. State not resetting properly between calls
2. Cooldown timer blocking subsequent attempts
3. Window state change not triggering on 2nd call
4. Call detection failing on 2nd call

---

## What I Added - Extensive Logging

I've added **diagnostic logging** to help us find the issue:

### New Logs You'll See:

```
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
Event type: TYPE_WINDOW_STATE_CHANGED from package: com.google.android.dialer
╔════════════════════════════════════════╗
║     SERVICE STATE DIAGNOSTIC           ║
╠════════════════════════════════════════╣
║ hasClickedRecord: false
║ hasClickedCallAssist: false
║ retryCount: 0
║ lastClickTime: 1234567890
║ currentTime: 1234567900
║ timeSinceLastClick: 10ms
║ cooldownRemaining: 9990ms
║ activeWindow: com.google.android.dialer
╚════════════════════════════════════════╝
```

---

## Testing Steps

### Test Sequence:

**Call 1:**
```
1. Close all apps
2. Make a call
3. Watch logcat
4. Note if it works or fails
5. End call
```

**Call 2 (Critical):**
```
6. Wait 15 seconds (clear cooldown)
7. Make another call
8. Watch logcat closely
9. THIS is where it fails for you
```

---

## What to Look For in Logs

### Call 1 (Works):

**Look for:**
```
✅ "Window state changed event received"
✅ "Active call detected!"
✅ "Resetting state: hasClickedRecord=false"
✅ "Starting Call Assist click attempts..."
✅ "Successfully clicked Call Assist button"
✅ "Successfully clicked record button"
```

---

### Call 2 (Fails):

**Look for these ISSUES:**

#### Issue 1: No Window State Change Event
```
❌ No "Window state changed event received" log

Cause: Window already Phone app, no state change
Solution: Content change trigger should catch it
```

#### Issue 2: Cooldown Active
```
⚠️ "COOLDOWN ACTIVE: XXXXms remaining"
⚠️ "Skipping auto-click due to cooldown period"

Cause: Cooldown from first call still active
Check: timeSinceLastClick should be > 10000ms
```

#### Issue 3: Flags Not Reset
```
❌ "hasClickedRecord: true" (should be false!)
❌ "hasClickedCallAssist: true" (should be false!)

Cause: Flags from first call not cleared
Solution: Should reset on window state change
```

#### Issue 4: Call Not Detected
```
❌ "No active call detected"

Cause: isCallActive() returning false
Solution: Check if chronometer/end call button present
```

---

## Specific Things to Check

### Check 1: State After First Call Ends

**End the first call, then check:**
```bash
# In logcat, look for last state dump
# Should show:
hasClickedRecord: true  (normal - first call succeeded)
hasClickedCallAssist: true  (normal - first call succeeded)
```

### Check 2: State When Second Call Starts

**When second call connects:**
```bash
# Should see:
"Window state changed event received"  ← Does this appear?
"Resetting state: hasClickedRecord=false"  ← Does this appear?
```

**If "Resetting state" doesn't appear:**
- Window state change event not firing
- OR: Call not detected (isCallActive returns false)

### Check 3: Cooldown Timer

**In the state diagnostic:**
```
timeSinceLastClick: XXXXX ms
cooldownRemaining: XXXXX ms
```

**If cooldownRemaining > 0:**
- You're making calls too quickly
- Wait 15 seconds between calls

---

## Commands to Run

### Clean Log View:
```bash
# Clear old logs
adb logcat -c

# Watch only our service
adb logcat -s AutoClickRecordService:*
```

### Focused on Issues:
```bash
# Look for state diagnostics
adb logcat -s AutoClickRecordService:* | grep -E "(STATE DIAGNOSTIC|hasClicked|cooldown|Window state changed)"
```

### Check if Events Fire:
```bash
# See all events
adb logcat -s AutoClickRecordService:* | grep "Event type"
```

---

## Expected vs. Actual

### First Call (Working):

**Expected:**
```
Event: Window state changed
State: hasClickedRecord=false, hasClickedCallAssist=false
Check: Active call? YES
Action: Reset state, start auto-click
Result: SUCCESS
```

**Actual:** ✅ Works (you confirmed)

---

### Second Call (Not Working):

**Expected:**
```
Event: Window state changed
State: hasClickedRecord=true (from first call)
Check: Active call? YES
Action: Reset state to false, start auto-click
Result: SUCCESS
```

**Actual:** ❌ Fails

**Possible Causes:**
1. Event not firing (log shows no event?)
2. Call not detected (log shows "No active call"?)
3. Cooldown active (log shows cooldown remaining?)
4. State not reset (log shows hasClicked still true after reset?)

---

## Test Matrix

| **Scenario** | **What to Check** |
|--------------|-------------------|
| Call 1 → Works | ✅ Baseline |
| Call 2 → Fails | ❓ Window state event? |
| | ❓ Cooldown cleared? |
| | ❓ State reset? |
| | ❓ Call detected? |
| Lock/unlock → Works | 💡 Window refresh helps |
| Reopen window → Works | 💡 Window change helps |

---

## Key Questions for Logs

**After you rebuild and test, tell me:**

### Question 1: Does Window State Event Fire?
```
On Call 2, do you see:
"Window state changed event received"?
  YES → Event fires, continue
  NO → Event doesn't fire, that's the problem!
```

### Question 2: Is Call Detected?
```
On Call 2, do you see:
"Active call detected!"?
  YES → Call detected, continue
  NO → Call not detected, that's the problem!
```

### Question 3: Are Flags Reset?
```
After seeing "Resetting state", do you see:
"hasClickedRecord=false"?
  YES → State reset, continue
  NO → State not reset, that's the problem!
```

### Question 4: Is Cooldown Clear?
```
In state diagnostic, is:
"cooldownRemaining: 0ms"?
  YES → Cooldown clear, continue
  NO → Still in cooldown, wait longer!
```

---

## Quick Diagnostic

**Run this test:**

```
1. Rebuild app
2. Make Call 1
3. Wait for recording to start (works)
4. End call
5. WAIT 20 SECONDS (ensure cooldown clear)
6. Make Call 2
7. Capture entire logcat from Call 2
8. Share the log
```

**I need to see:**
- State diagnostic at start of Call 2
- Whether "Window state changed" appears
- Whether "Active call detected" appears
- Whether state gets reset
- Whether attempts start

---

## Hypothesis

Based on "worked once, then stopped":

**Most Likely:**
```
Issue: Window state change event NOT firing on Call 2
Reason: Window already Phone app, no state "change"
Solution: Content change trigger should catch it
Status: I added content change handling
```

**Second Most Likely:**
```
Issue: Cooldown still active
Reason: Making calls too quickly (< 10 seconds apart)
Solution: Wait 15 seconds between test calls
Status: Check timeSinceLastClick in logs
```

**Third Most Likely:**
```
Issue: State not resetting
Reason: Flags not cleared between calls
Solution: Should reset on window state change
Status: Added explicit logging of reset
```

---

## What to Send Me

After testing Call 1 and Call 2:

**Please share:**
1. Full logcat from Call 2 (when it fails)
2. Specifically the "STATE DIAGNOSTIC" section
3. Whether you see "Window state changed event received"
4. Time between Call 1 and Call 2

**This will tell me:**
- If events are firing
- If cooldown is the issue
- If state is resetting
- If call is being detected

---

## Temporary Workaround

While we debug:

**Option 1:** Wait 15+ seconds between calls
**Option 2:** Lock/unlock after each call (forces window refresh)
**Option 3:** Close and reopen Phone app between calls

But we'll find and fix the root cause! 🎯

---

**Rebuild now and share the logcat from Call 2!**
