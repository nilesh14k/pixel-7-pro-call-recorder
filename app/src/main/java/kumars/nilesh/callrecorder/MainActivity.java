package kumars.nilesh.callrecorder;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

import java.util.Locale;

public class MainActivity extends AppCompatActivity implements HomeFragment.StatusUpdateListener {

    private static final int PERMISSION_REQUEST_CODE = 100;

    // Header views
    private View statusRingOuter;
    private MaterialCardView statusCircle;
    private ImageView statusIcon;
    private TextView mainStatusText;
    private TextView mainStatusSubtitle;

    // Recording banner views
    private MaterialCardView recordingBanner;
    private View recordingIndicator;
    private TextView recordingStatusText;
    private TextView recordingDuration;

    // Tab views
    private TabLayout tabLayout;
    private ViewPager2 viewPager;
    private ViewPagerAdapter pagerAdapter;

    // State
    private Handler handler = new Handler(Looper.getMainLooper());
    private boolean isRecording = false;
    private long recordingStartTime = 0;
    private ObjectAnimator pulseAnimator;

    // Recording duration update runnable
    private Runnable durationUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            if (isRecording) {
                updateRecordingDuration();
                handler.postDelayed(this, 1000);
            }
        }
    };

    // Broadcast receiver for recording events
    private BroadcastReceiver recordingReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if ("kumars.nilesh.callrecorder.RECORDING_STARTED".equals(action)) {
                String app = intent.getStringExtra("app");
                String contact = intent.getStringExtra("contact");
                showRecordingBanner(app, contact);
            } else if ("kumars.nilesh.callrecorder.RECORDING_STOPPED".equals(action)) {
                hideRecordingBanner();
                // Refresh recordings list
                if (pagerAdapter != null && pagerAdapter.getRecordingsFragment() != null) {
                    pagerAdapter.getRecordingsFragment().loadRecordings();
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Apply Material You dynamic colors
        DynamicColors.applyToActivityIfAvailable(this);

        super.onCreate(savedInstanceState);

        // Enable edge-to-edge display
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        setContentView(R.layout.activity_main);

        // Handle system bar insets
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        initViews();
        setupTabs();
        checkPermissions();

        // Register broadcast receiver
        IntentFilter filter = new IntentFilter();
        filter.addAction("kumars.nilesh.callrecorder.RECORDING_STARTED");
        filter.addAction("kumars.nilesh.callrecorder.RECORDING_STOPPED");
        LocalBroadcastManager.getInstance(this).registerReceiver(recordingReceiver, filter);
    }

    private void initViews() {
        // Header views
        statusRingOuter = findViewById(R.id.status_ring_outer);
        statusCircle = findViewById(R.id.status_circle);
        statusIcon = findViewById(R.id.status_icon);
        mainStatusText = findViewById(R.id.main_status_text);
        mainStatusSubtitle = findViewById(R.id.main_status_subtitle);

        // Recording banner views
        recordingBanner = findViewById(R.id.recording_banner);
        recordingIndicator = findViewById(R.id.recording_indicator);
        recordingStatusText = findViewById(R.id.recording_status_text);
        recordingDuration = findViewById(R.id.recording_duration);

        // Tab views
        tabLayout = findViewById(R.id.tab_layout);
        viewPager = findViewById(R.id.view_pager);
    }

    private void setupTabs() {
        pagerAdapter = new ViewPagerAdapter(this);
        viewPager.setAdapter(pagerAdapter);

        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            if (position == 0) {
                tab.setText("Home");
            } else {
                tab.setText("Recordings");
            }
        }).attach();

        // Delay setting listener to ensure fragment is created
        handler.postDelayed(() -> {
            if (pagerAdapter.getHomeFragment() != null) {
                pagerAdapter.getHomeFragment().setStatusUpdateListener(this);
            }
        }, 100);
    }

    private void checkPermissions() {
        // Check for POST_NOTIFICATIONS permission (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        PERMISSION_REQUEST_CODE + 1);
            }
        }
    }

    @Override
    public void onStatusUpdated(boolean phoneEnabled, boolean audioGranted) {
        // Update header status
        updateMainStatus(phoneEnabled, audioGranted);

        // Update status ring
        if (phoneEnabled) {
            statusRingOuter.setBackgroundResource(R.drawable.status_ring_active);
        } else {
            statusRingOuter.setBackgroundResource(R.drawable.status_ring_inactive);
        }
    }

    private void updateMainStatus(boolean phoneEnabled, boolean audioGranted) {
        if (phoneEnabled) {
            // Ready!
            statusIcon.setImageResource(R.drawable.ic_check);
            statusIcon.setImageTintList(ContextCompat.getColorStateList(this, R.color.status_enabled));
            mainStatusText.setText("Ready to Record");
            mainStatusSubtitle.setText("Service is enabled");
        } else {
            // Not enabled
            statusIcon.setImageResource(R.drawable.ic_mic_off);
            statusIcon.setImageTintList(ContextCompat.getColorStateList(this, R.color.status_disabled));
            mainStatusText.setText("Setup Required");
            mainStatusSubtitle.setText("Enable service to start recording");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Initial status update
        boolean phoneEnabled = AccessibilityHelper.isAutoClickServiceEnabled(this);
        boolean audioGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        updateMainStatus(phoneEnabled, audioGranted);
        onStatusUpdated(phoneEnabled, audioGranted);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        LocalBroadcastManager.getInstance(this).unregisterReceiver(recordingReceiver);
        stopPulseAnimation();
        handler.removeCallbacks(durationUpdateRunnable);
    }

    private void showRecordingBanner(String app, String contact) {
        isRecording = true;
        recordingStartTime = System.currentTimeMillis();

        recordingStatusText.setText("Recording call...");
        recordingDuration.setText("00:00");
        recordingBanner.setVisibility(View.VISIBLE);

        // Start pulse animation
        startPulseAnimation();

        // Start duration updates
        handler.post(durationUpdateRunnable);
    }

    private void hideRecordingBanner() {
        isRecording = false;
        recordingBanner.setVisibility(View.GONE);
        stopPulseAnimation();
        handler.removeCallbacks(durationUpdateRunnable);
    }

    private void updateRecordingDuration() {
        long elapsed = System.currentTimeMillis() - recordingStartTime;
        long seconds = (elapsed / 1000) % 60;
        long minutes = (elapsed / 1000) / 60;
        recordingDuration.setText(String.format(Locale.US, "%02d:%02d", minutes, seconds));
    }

    private void startPulseAnimation() {
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
        }

        pulseAnimator = ObjectAnimator.ofFloat(recordingIndicator, "alpha", 1f, 0.3f, 1f);
        pulseAnimator.setDuration(1000);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        pulseAnimator.start();
    }

    private void stopPulseAnimation() {
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
    }
}
