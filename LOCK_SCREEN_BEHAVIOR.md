# Lock Screen Behavior & Limitations

## Your Question: What Happens When Screen is Locked/Off?

This is a **critical scenario** that has specific limitations on Android devices with secure lock screens.

---

## The Reality: Android Security Restrictions

### 🔒 **Secure Lock Screens Block Accessibility Services**

Android intentionally restricts accessibility services from interacting with secure lock screens (PIN, password, pattern) to prevent:
- Malicious apps from bypassing lock screens
- Unauthorized access to secure content
- Privacy violations

This is a **security feature**, not a bug.

---

## Different Scenarios

### Scenario 1: ✅ **No Lock Screen / Simple Swipe Lock**
**What Happens:**
1. Call comes in → Screen wakes up
2. User answers call
3. In-call UI appears
4. **Service can access and click buttons** ✓

**Status:** **WORKS PERFECTLY**

---

### Scenario 2: ⚠️ **PIN/Password/Pattern Lock (SECURE)**
**What Happens:**
1. Call comes in → Screen wakes up with lock screen
2. User answers call (from lock screen)
3. In-call UI appears **but screen is still locked**
4. **Service CANNOT click buttons until phone is unlocked** ✗

**Status:** **REQUIRES UNLOCKING PHONE**

---

### Scenario 3: ⚠️ **Screen Off**
**What Happens:**
1. Call comes in → Screen turns on automatically (Android feature)
2. Proceeds to Scenario 1 or 2 depending on lock type

**Status:** Screen typically wakes up automatically for calls

---

## What I've Added

### 1. Lock Screen Detection
The service now checks and logs:
```
D/AutoClickRecordService: Screen state: ON/OFF
D/AutoClickRecordService: Lock state: LOCKED/UNLOCKED
W/AutoClickRecordService: Device has SECURE lock (PIN/password/pattern)
W/AutoClickRecordService: Accessibility services may have LIMITED access on secure lock screens
```

### 2. Extended Retry Logic
- **If locked**: Retries every 2 seconds (instead of 1 second)
- Gives user time to unlock phone during call
- Up to 5 attempts = 10 seconds to unlock

### 3. Enhanced Flags
Added to accessibility config:
```xml
android:accessibilityFlags="flagRequestFilterKeyEvents"
android:canRequestFilterKeyEvents="true"
```
These request permission to work on lock screens, but Android may still restrict based on security policy.

### 4. Better Error Messages
When it fails, logs explain why:
```
E/AutoClickRecordService: Screen is still LOCKED - This may be why the service couldn't click buttons
E/AutoClickRecordService: Please unlock your phone during calls for auto-click to work
```

---

## How Pixel 7 Pro Handles This

### Google Pixel Specific Behavior:
1. **Incoming calls on locked screen:**
   - Full-screen incoming call UI appears
   - Answer button accessible even when locked
   - **After answering, in-call UI is on lock screen**
   - Call Assist and controls may be accessible, but **clicking may be blocked**

2. **Secure Lock:**
   - Pixel 7 Pro likely has fingerprint or face unlock
   - **Quick unlock is possible** without typing PIN

3. **Best Practice for Pixel:**
   - Answer call
   - **Quick fingerprint/face unlock**
   - Service immediately clicks Call Assist + Record

---

## Workarounds & Solutions

### ✅ Solution 1: **Quick Unlock (RECOMMENDED)**
1. Call comes in (screen locked)
2. Answer the call
3. **Immediately unlock with fingerprint/face** (takes <1 second)
4. Service automatically clicks Record

**Why this works:** Service retries every 2 seconds for 10 seconds, giving you time to unlock.

---

### ✅ Solution 2: **Disable Secure Lock** (Not Recommended for Security)
Settings → Security → Screen Lock → None/Swipe

**Why this works:** No secure lock = service can click buttons

**⚠️ Warning:** Reduces phone security

---

### ✅ Solution 3: **Smart Lock (Pixel Feature)**
Settings → Security → Smart Lock
- Trusted places (home)
- Trusted devices (Bluetooth headset)
- On-body detection

**Why this works:** Phone stays unlocked in trusted conditions

**Best for:** Home/office calls where you're in safe environment

---

### ❌ Solution 4: **Root/System App** (Advanced)
Making the app a system app or using root access could bypass restrictions.

**Not recommended:** Complex, voids warranty, security risk

---

## Testing Different Scenarios

### Test 1: Unlocked Phone
```bash
1. Keep phone unlocked
2. Make a call
3. Check logs
Expected: "Screen is unlocked - Service should work normally"
Result: ✅ Should work
```

### Test 2: Simple Swipe Lock
```bash
1. Set lock screen to "Swipe" (no PIN)
2. Lock phone
3. Receive a call
4. Answer call
5. Check logs
Expected: Service works normally
Result: ✅ Should work
```

### Test 3: Secure Lock (PIN) WITHOUT Unlocking
```bash
1. Set lock screen to PIN/password/pattern
2. Lock phone
3. Receive a call
4. Answer call (don't unlock)
5. Wait and check logs
Expected: "Screen is still LOCKED - This may be why the service couldn't click"
Result: ❌ Won't work until unlocked
```

### Test 4: Secure Lock (PIN) WITH Quick Unlock
```bash
1. Set lock screen to PIN/fingerprint
2. Lock phone
3. Receive a call
4. Answer call
5. **Immediately unlock with fingerprint**
6. Check logs
Expected: "Screen is unlocked" → Service clicks buttons
Result: ✅ Works!
```

### Test 5: Smart Lock Enabled
```bash
1. Enable Smart Lock (e.g., home location or Bluetooth device)
2. Phone is "locked" but Smart Lock keeps it unlocked
3. Receive a call
4. Answer call
5. Check logs
Expected: Phone treated as unlocked, service works
Result: ✅ Works!
```

---

## What You'll See in Logs

### Unlocked Phone:
```
D/AutoClickRecordService: Screen state: ON
D/AutoClickRecordService: Lock state: UNLOCKED
I/AutoClickRecordService: Screen is unlocked - Service should work normally
D/AutoClickRecordService: Found call chronometer: 00:02 - Call is active!
I/AutoClickRecordService: Active call detected! Starting auto-click process...
I/AutoClickRecordService: Successfully clicked Call Assist button!
I/AutoClickRecordService: Successfully clicked record button!
```

### Locked Phone (Failed):
```
D/AutoClickRecordService: Screen state: ON
D/AutoClickRecordService: Lock state: LOCKED
W/AutoClickRecordService: Screen is LOCKED
W/AutoClickRecordService: Device has SECURE lock (PIN/password/pattern)
W/AutoClickRecordService: Accessibility services may have LIMITED access
D/AutoClickRecordService: Found call chronometer: 00:02 - Call is active!
I/AutoClickRecordService: Active call detected! Starting auto-click process...
W/AutoClickRecordService: Cannot access UI - screen may be locked or off
D/AutoClickRecordService: Will retry after screen is unlocked...
[Retries 5 times...]
E/AutoClickRecordService: Screen is still LOCKED - This may be why the service couldn't click
E/AutoClickRecordService: Please unlock your phone during calls for auto-click to work
```

### Locked Phone Then Unlocked (Success):
```
D/AutoClickRecordService: Lock state: LOCKED
[Retries...]
D/AutoClickRecordService: Will retry after screen is unlocked...
[User unlocks phone]
D/AutoClickRecordService: Attempting to click Call Assist button (attempt 3/5)
I/AutoClickRecordService: Successfully clicked Call Assist button!
I/AutoClickRecordService: Successfully clicked record button!
```

---

## Recommendations for Pixel 7 Pro Users

### Best Setup:
1. **Enable Smart Lock** for home/trusted devices
   - Settings → Security & privacy → More security settings → Smart Lock
   - Add your home location
   - Add your Bluetooth headset/earbuds

2. **Use Biometric Unlock**
   - Fingerprint sensor is fast
   - Face unlock on Pixel 7 Pro is instant

3. **During Calls:**
   - Answer the call
   - **Quick fingerprint unlock** (if locked)
   - Service handles the rest

### What to Expect:
- **At home with Smart Lock:** Works automatically ✓
- **With trusted Bluetooth device:** Works automatically ✓
- **Outside with secure lock:** Quick fingerprint unlock needed ✓
- **Total time to unlock:** <1 second ✓

---

## Android Permissions Explained

### Why Can't We Just Request a Permission?

There is **NO permission** that allows accessibility services to:
- Bypass secure lock screens
- Interact with lock screen UI without restrictions
- Override Android security policies

This is **by design** for security reasons.

### What We CAN Do:
✅ Request to work on lock screen (`flagRequestFilterKeyEvents`)
✅ Detect when screen is locked (log warnings)
✅ Retry with longer delays to allow unlocking
✅ Provide clear error messages

### What We CANNOT Do:
❌ Force unlock the screen
❌ Bypass PIN/password/pattern
❌ Click buttons on secure lock screens without user unlocking

---

## Summary

### ✅ **Works Automatically:**
- No lock screen
- Simple swipe lock
- Smart Lock enabled (home/trusted device)
- Phone already unlocked

### ⚠️ **Requires Quick Unlock:**
- Secure lock (PIN/password/pattern/biometric)
- Answer call → Unlock with fingerprint/face → Auto-click works

### ❌ **Won't Work:**
- Secure lock + never unlocking during call
- Screen permissions denied in settings
- Phone in ultra power-saving mode

### 🎯 **Recommended Solution:**
**Enable Smart Lock for your home location or trusted Bluetooth devices**
- Zero additional steps needed
- Maintains security when away from home
- Perfect for Pixel 7 Pro users

---

## Configuration Checklist

Setup for best experience:

- [ ] Accessibility service enabled
- [ ] Smart Lock configured (home/Bluetooth)
- [ ] Fingerprint enrolled (for quick unlock)
- [ ] Test with locked screen + quick unlock
- [ ] Verify logs show successful clicks

---

This is a **known Android limitation**, not a bug in the service. The service is designed to work as soon as the phone is unlocked, making it compatible with Pixel 7 Pro's security features while still providing automation.
