# Quick Answer: Lock Screen Calls

## The Short Answer

### ✅ **Will Work IF:**
- Phone is unlocked when call connects
- You have **Smart Lock** enabled (home/Bluetooth)
- You use **simple swipe lock** (no PIN)
- You **quick unlock with fingerprint** after answering (takes <1 sec)

### ❌ **Won't Work IF:**
- Phone has **secure lock** (PIN/password/pattern) AND you never unlock it during the call
- Android **security blocks** accessibility services on locked screens for privacy

---

## What I've Done

### 1. **Added Lock Screen Detection**
Service now checks and logs:
- Is screen on/off?
- Is phone locked?
- Is it a secure lock?

### 2. **Extended Retry Time**
- Retries every **2 seconds** if locked (instead of 1)
- Gives you **10 seconds** to unlock
- As soon as you unlock → clicks automatically

### 3. **Better Logging**
Tells you in logs if lock screen is blocking it

---

## Best Solution for Pixel 7 Pro

### Enable **Smart Lock** (RECOMMENDED):
**Settings → Security → Smart Lock**
- ✅ **Trusted places** → Add "Home"
- ✅ **Trusted devices** → Add your Bluetooth headset
- ✅ **On-body detection** → Keeps unlocked in pocket

**Result:** Phone stays unlocked at home/with headset → Service works automatically!

---

## Workflow With Secure Lock

If you keep secure lock enabled:

```
Call comes in (screen locked)
    ↓
Answer the call
    ↓
Quick fingerprint unlock (<1 second)
    ↓
Service automatically clicks Call Assist + Record
    ↓
Done!
```

**Total extra time needed: ~1 second**

---

## Why This Limitation Exists

Android **intentionally** blocks accessibility services on secure lock screens to prevent:
- Malicious apps from bypassing locks
- Unauthorized access
- Privacy violations

**This is a security feature, not a bug.**

---

## What to Do Now

1. **Rebuild and install** the updated app
2. **Choose your approach:**
   - **Option A (Best):** Enable Smart Lock for home/Bluetooth
   - **Option B:** Quick fingerprint unlock after answering
   - **Option C:** Use simple swipe lock (less secure)
3. **Test both scenarios:**
   - Unlocked call → Should work automatically
   - Locked call → Unlock quickly → Should work

---

## Expected Logs

### If Locked:
```
W/AutoClickRecordService: Screen is LOCKED
W/AutoClickRecordService: Device has SECURE lock
W/AutoClickRecordService: Will retry after screen is unlocked...
[Retries 5 times with 2-second delays]
```

### After You Unlock:
```
I/AutoClickRecordService: Successfully clicked Call Assist button!
I/AutoClickRecordService: Successfully clicked record button!
```

---

**Bottom line:** Service is ready for lock screen scenarios. You just need to either enable Smart Lock or do a quick fingerprint unlock after answering. Pixel 7 Pro's fingerprint sensor makes this seamless!
