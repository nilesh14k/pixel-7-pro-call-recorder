package kumars.nilesh.callrecorder;

import android.database.Cursor;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RecordingsFragment extends Fragment {

    private RecyclerView recyclerView;
    private LinearLayout emptyState;
    private RecordingsAdapter adapter;
    private List<RecordingInfo> recordings = new ArrayList<>();

    // Media player
    private MediaPlayer mediaPlayer;
    private BottomSheetDialog playerDialog;
    private Handler handler = new Handler(Looper.getMainLooper());
    private boolean isPlaying = false;
    private RecordingInfo currentRecording;

    // Player views
    private TextView playerTitle;
    private TextView playerSubtitle;
    private SeekBar playerSeekbar;
    private TextView playerCurrentTime;
    private TextView playerTotalTime;
    private FloatingActionButton btnPlayPause;
    private float currentSpeed = 1.0f;

    private Runnable updateSeekbarRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer != null && isPlaying) {
                int currentPos = mediaPlayer.getCurrentPosition();
                playerSeekbar.setProgress(currentPos);
                playerCurrentTime.setText(formatDuration(currentPos));
                handler.postDelayed(this, 100);
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_recordings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        recyclerView = view.findViewById(R.id.recordings_recycler);
        emptyState = view.findViewById(R.id.empty_state);

        adapter = new RecordingsAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadRecordings();
    }

    @Override
    public void onPause() {
        super.onPause();
        stopPlayback();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        releaseMediaPlayer();
    }

    public void loadRecordings() {
        recordings.clear();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            String[] projection = {
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.SIZE
            };

            String selection = MediaStore.Audio.Media.RELATIVE_PATH + " LIKE ?";
            String[] selectionArgs = new String[]{"%CallRecordings%"};
            String sortOrder = MediaStore.Audio.Media.DATE_ADDED + " DESC";

            try (Cursor cursor = requireContext().getContentResolver().query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder)) {

                if (cursor != null) {
                    int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                    int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME);
                    int dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED);
                    int durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                    int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE);

                    while (cursor.moveToNext()) {
                        long id = cursor.getLong(idColumn);
                        String name = cursor.getString(nameColumn);
                        long dateAdded = cursor.getLong(dateColumn) * 1000;
                        long duration = cursor.getLong(durationColumn);
                        long size = cursor.getLong(sizeColumn);

                        Uri uri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, String.valueOf(id));

                        RecordingInfo info = new RecordingInfo();
                        info.uri = uri;
                        info.name = formatRecordingName(name);
                        info.filename = name;
                        info.dateStr = formatDate(dateAdded);
                        info.durationStr = formatDuration(duration);
                        info.durationMs = duration;
                        info.sizeStr = formatSize(size);
                        info.appType = getAppType(name);

                        recordings.add(info);
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        adapter.notifyDataSetChanged();
        updateEmptyState();
    }

    private void updateEmptyState() {
        if (recordings.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            emptyState.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    private String formatRecordingName(String filename) {
        if (filename == null) return "Recording";

        String name = filename.replace(".m4a", "").replace(".mp4", "");
        String[] parts = name.split("_");

        if (parts.length >= 2) {
            String app = parts[0];
            String contact = parts[1].replace("_", " ");
            return app + " - " + contact;
        }

        return name;
    }

    private String getAppType(String filename) {
        if (filename == null) return "unknown";
        String lower = filename.toLowerCase();
        if (lower.startsWith("whatsapp")) return "whatsapp";
        if (lower.startsWith("instagram")) return "instagram";
        if (lower.startsWith("messenger")) return "messenger";
        if (lower.startsWith("telegram")) return "telegram";
        if (lower.startsWith("snapchat")) return "snapchat";
        if (lower.startsWith("discord")) return "discord";
        if (lower.startsWith("signal")) return "signal";
        if (lower.startsWith("viber")) return "viber";
        return "voip";
    }

    private String formatDate(long timestamp) {
        long now = System.currentTimeMillis();
        long diff = now - timestamp;

        if (diff < 24 * 60 * 60 * 1000) {
            SimpleDateFormat sdf = new SimpleDateFormat("h:mm a", Locale.getDefault());
            return "Today, " + sdf.format(new Date(timestamp));
        }

        if (diff < 48 * 60 * 60 * 1000) {
            SimpleDateFormat sdf = new SimpleDateFormat("h:mm a", Locale.getDefault());
            return "Yesterday, " + sdf.format(new Date(timestamp));
        }

        if (diff < 7 * 24 * 60 * 60 * 1000) {
            SimpleDateFormat sdf = new SimpleDateFormat("EEEE, h:mm a", Locale.getDefault());
            return sdf.format(new Date(timestamp));
        }

        SimpleDateFormat sdf = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault());
        return sdf.format(new Date(timestamp));
    }

    private String formatDuration(long millis) {
        long seconds = (millis / 1000) % 60;
        long minutes = (millis / 1000) / 60;
        long hours = minutes / 60;
        minutes = minutes % 60;

        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format(Locale.US, "%d:%02d", minutes, seconds);
        }
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private void showPlayer(RecordingInfo recording) {
        currentRecording = recording;

        // Create bottom sheet dialog
        playerDialog = new BottomSheetDialog(requireContext());
        View playerView = getLayoutInflater().inflate(R.layout.bottom_sheet_player, null);
        playerDialog.setContentView(playerView);

        // Initialize player views
        playerTitle = playerView.findViewById(R.id.player_title);
        playerSubtitle = playerView.findViewById(R.id.player_subtitle);
        playerSeekbar = playerView.findViewById(R.id.player_seekbar);
        playerCurrentTime = playerView.findViewById(R.id.player_current_time);
        playerTotalTime = playerView.findViewById(R.id.player_total_time);
        btnPlayPause = playerView.findViewById(R.id.btn_play_pause);
        ImageButton btnRewind = playerView.findViewById(R.id.btn_rewind);
        ImageButton btnForward = playerView.findViewById(R.id.btn_forward);
        Chip speed05x = playerView.findViewById(R.id.speed_0_5x);
        Chip speed1x = playerView.findViewById(R.id.speed_1x);
        Chip speed15x = playerView.findViewById(R.id.speed_1_5x);
        Chip speed2x = playerView.findViewById(R.id.speed_2x);

        // Set recording info
        playerTitle.setText(recording.name);
        playerSubtitle.setText(recording.dateStr + " • " + recording.sizeStr);
        playerTotalTime.setText(recording.durationStr);
        playerCurrentTime.setText("0:00");

        // Initialize media player
        try {
            releaseMediaPlayer();
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(requireContext(), recording.uri);
            mediaPlayer.prepare();

            int duration = mediaPlayer.getDuration();
            playerSeekbar.setMax(duration);
            playerTotalTime.setText(formatDuration(duration));

            mediaPlayer.setOnCompletionListener(mp -> {
                isPlaying = false;
                btnPlayPause.setImageResource(R.drawable.ic_play);
                playerSeekbar.setProgress(0);
                playerCurrentTime.setText("0:00");
                handler.removeCallbacks(updateSeekbarRunnable);
            });

        } catch (Exception e) {
            Snackbar.make(requireView(), "Error loading audio", Snackbar.LENGTH_SHORT).show();
            return;
        }

        // Play/Pause button
        btnPlayPause.setOnClickListener(v -> togglePlayback());

        // Rewind 10 seconds
        btnRewind.setOnClickListener(v -> {
            if (mediaPlayer != null) {
                int newPos = Math.max(0, mediaPlayer.getCurrentPosition() - 10000);
                mediaPlayer.seekTo(newPos);
                playerSeekbar.setProgress(newPos);
                playerCurrentTime.setText(formatDuration(newPos));
            }
        });

        // Forward 10 seconds
        btnForward.setOnClickListener(v -> {
            if (mediaPlayer != null) {
                int newPos = Math.min(mediaPlayer.getDuration(), mediaPlayer.getCurrentPosition() + 10000);
                mediaPlayer.seekTo(newPos);
                playerSeekbar.setProgress(newPos);
                playerCurrentTime.setText(formatDuration(newPos));
            }
        });

        // Seekbar
        playerSeekbar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && mediaPlayer != null) {
                    mediaPlayer.seekTo(progress);
                    playerCurrentTime.setText(formatDuration(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Speed controls
        View.OnClickListener speedClickListener = v -> {
            speed05x.setChecked(v == speed05x);
            speed1x.setChecked(v == speed1x);
            speed15x.setChecked(v == speed15x);
            speed2x.setChecked(v == speed2x);

            if (v == speed05x) currentSpeed = 0.5f;
            else if (v == speed1x) currentSpeed = 1.0f;
            else if (v == speed15x) currentSpeed = 1.5f;
            else if (v == speed2x) currentSpeed = 2.0f;

            if (mediaPlayer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                mediaPlayer.setPlaybackParams(mediaPlayer.getPlaybackParams().setSpeed(currentSpeed));
            }
        };

        speed05x.setOnClickListener(speedClickListener);
        speed1x.setOnClickListener(speedClickListener);
        speed15x.setOnClickListener(speedClickListener);
        speed2x.setOnClickListener(speedClickListener);

        // Handle dialog dismiss
        playerDialog.setOnDismissListener(dialog -> stopPlayback());

        playerDialog.show();

        // Auto-play
        togglePlayback();
    }

    private void togglePlayback() {
        if (mediaPlayer == null) return;

        if (isPlaying) {
            mediaPlayer.pause();
            isPlaying = false;
            btnPlayPause.setImageResource(R.drawable.ic_play);
            handler.removeCallbacks(updateSeekbarRunnable);
        } else {
            mediaPlayer.start();
            isPlaying = true;
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            handler.post(updateSeekbarRunnable);

            // Apply current speed
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                mediaPlayer.setPlaybackParams(mediaPlayer.getPlaybackParams().setSpeed(currentSpeed));
            }
        }
    }

    private void stopPlayback() {
        isPlaying = false;
        handler.removeCallbacks(updateSeekbarRunnable);
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
            } catch (Exception e) {
                // Ignore
            }
        }
    }

    private void releaseMediaPlayer() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.release();
            } catch (Exception e) {
                // Ignore
            }
            mediaPlayer = null;
        }
    }

    // Inner class for recording info
    static class RecordingInfo {
        Uri uri;
        String name;
        String filename;
        String dateStr;
        String durationStr;
        long durationMs;
        String sizeStr;
        String appType;
    }

    // Adapter class
    class RecordingsAdapter extends RecyclerView.Adapter<RecordingsAdapter.ViewHolder> {

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_recording, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            RecordingInfo recording = recordings.get(position);
            holder.nameText.setText(recording.name);
            holder.infoText.setText(recording.dateStr + " • " + recording.sizeStr);
            holder.durationText.setText(recording.durationStr);

            holder.itemView.setOnClickListener(v -> showPlayer(recording));
        }

        @Override
        public int getItemCount() {
            return recordings.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView nameText;
            TextView infoText;
            TextView durationText;

            ViewHolder(View itemView) {
                super(itemView);
                nameText = itemView.findViewById(R.id.recording_name);
                infoText = itemView.findViewById(R.id.recording_info);
                durationText = itemView.findViewById(R.id.recording_duration);
            }
        }
    }
}
