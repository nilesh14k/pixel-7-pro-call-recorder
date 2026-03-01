package kumars.nilesh.callrecorder;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.snackbar.Snackbar;

public class HomeFragment extends Fragment {

    private static final long STATUS_UPDATE_INTERVAL = 2000;

    private MaterialCardView phoneStatusChip;
    private TextView phoneStatusText;
    private TextView audioPermissionStatus;
    private MaterialCardView phoneServiceCard;
    private MaterialCardView audioPermissionCard;
    private MaterialCardView settingsCard;

    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable statusUpdateRunnable;
    private StatusUpdateListener statusListener;

    public interface StatusUpdateListener {
        void onStatusUpdated(boolean phoneEnabled, boolean audioGranted);
    }

    public void setStatusUpdateListener(StatusUpdateListener listener) {
        this.statusListener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        setupClickListeners();

        statusUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                updateStatus();
                handler.postDelayed(this, STATUS_UPDATE_INTERVAL);
            }
        };
    }

    private void initViews(View view) {
        phoneStatusChip = view.findViewById(R.id.phone_status_chip);
        phoneStatusText = view.findViewById(R.id.phone_status_text);
        audioPermissionStatus = view.findViewById(R.id.audio_permission_status);
        phoneServiceCard = view.findViewById(R.id.phone_service_card);
        audioPermissionCard = view.findViewById(R.id.audio_permission_card);
        settingsCard = view.findViewById(R.id.settings_card);
    }

    private void setupClickListeners() {
        phoneServiceCard.setOnClickListener(v -> {
            AccessibilityHelper.openAccessibilitySettings(requireContext());
        });

        audioPermissionCard.setOnClickListener(v -> {
            if (!hasAudioPermission()) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 100);
            }
        });

        settingsCard.setOnClickListener(v -> {
            AccessibilityHelper.openAccessibilitySettings(requireContext());
        });
    }

    private boolean hasAudioPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 100) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Snackbar.make(requireView(), "Microphone permission granted", Snackbar.LENGTH_SHORT).show();
            }
            updateStatus();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateStatus();
        handler.post(statusUpdateRunnable);
    }

    @Override
    public void onPause() {
        super.onPause();
        handler.removeCallbacks(statusUpdateRunnable);
    }

    public void updateStatus() {
        if (getContext() == null) return;

        boolean phoneEnabled = AccessibilityHelper.isAutoClickServiceEnabled(requireContext());
        boolean audioGranted = hasAudioPermission();

        // Update phone service status chip
        if (phoneEnabled) {
            phoneStatusChip.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.status_enabled));
            phoneStatusText.setText("ON");
        } else {
            phoneStatusChip.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.status_disabled));
            phoneStatusText.setText("OFF");
        }

        // Update permission status
        if (audioGranted) {
            audioPermissionStatus.setText("Granted");
            audioPermissionStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_enabled));
        } else {
            audioPermissionStatus.setText("Required");
            audioPermissionStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_error));
        }

        // Notify listener
        if (statusListener != null) {
            statusListener.onStatusUpdated(phoneEnabled, audioGranted);
        }
    }
}
