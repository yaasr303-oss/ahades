package com.qalam.hadith;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());

    private List<Hadith> hadiths;
    private HadithAdapter adapter;
    private RecyclerView list;
    private View playerView;
    private TextView playerTitle;
    private TextView playerNarrator;
    private TextView timeCurrent;
    private TextView timeTotal;
    private SeekBar seekBar;
    private ImageView playIcon;

    private PlaybackService service;
    private boolean bound;
    private boolean userSeeking;
    private boolean playerShown;
    private boolean lastPlaying;
    private boolean iconInitialised;
    private int pendingIndex = -1;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((PlaybackService.LocalBinder) binder).getService();
            service.setListener(MainActivity.this::refreshPlayer);
            if (pendingIndex >= 0) {
                service.play(pendingIndex);
                pendingIndex = -1;
            }
            refreshPlayer();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        hadiths = HadithRepository.load(this);

        View root = findViewById(R.id.root);
        final View content = findViewById(R.id.content);
        list = findViewById(R.id.list);
        playerView = findViewById(R.id.player);
        playerTitle = findViewById(R.id.player_title);
        playerNarrator = findViewById(R.id.player_narrator);
        timeCurrent = findViewById(R.id.player_current);
        timeTotal = findViewById(R.id.player_total);
        seekBar = findViewById(R.id.player_seek);
        playIcon = findViewById(R.id.player_play_icon);
        EditText search = findViewById(R.id.search);
        final TextView empty = findViewById(R.id.empty);
        View btnPlay = findViewById(R.id.btn_play);
        View btnRewind = findViewById(R.id.btn_rewind);
        View btnForward = findViewById(R.id.btn_forward);

        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), root);
        controller.setAppearanceLightStatusBars(!night);
        controller.setAppearanceLightNavigationBars(!night);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            content.setPadding(bars.left, bars.top, bars.right, 0);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) playerView.getLayoutParams();
            lp.bottomMargin = bars.bottom + dp(12);
            lp.leftMargin = bars.left + dp(12);
            lp.rightMargin = bars.right + dp(12);
            playerView.setLayoutParams(lp);
            list.setPadding(list.getPaddingLeft(), list.getPaddingTop(), list.getPaddingRight(),
                    bars.bottom + dp(230));
            return insets;
        });

        adapter = new HadithAdapter(hadiths, this::onHadithClicked);
        adapter.setOnFiltered(count -> {
            empty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
            list.scheduleLayoutAnimation();
        });
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        PressEffect.apply(btnPlay, 0.9f);
        PressEffect.apply(btnRewind, 0.88f);
        PressEffect.apply(btnForward, 0.88f);

        btnPlay.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (service != null) service.toggle();
        });
        btnRewind.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (service != null) service.seekBy(-10_000);
        });
        btnForward.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (service != null) service.seekBy(10_000);
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) timeCurrent.setText(format(progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                userSeeking = false;
                if (service != null) service.seekTo(bar.getProgress());
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        bindService(new Intent(this, PlaybackService.class), connection, Context.BIND_AUTO_CREATE);
        bound = true;
        handler.post(ticker);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(ticker);
        if (bound) {
            if (service != null) service.setListener(null);
            unbindService(connection);
            bound = false;
            service = null;
        }
        super.onStop();
    }

    private void onHadithClicked(Hadith hadith) {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        ContextCompat.startForegroundService(this, new Intent(this, PlaybackService.class));
        int index = hadith.number - 1;
        if (service != null) {
            service.play(index);
        } else {
            pendingIndex = index;
        }
        showPlayer();
        final int number = hadith.number;
        list.postDelayed(() -> {
            int pos = adapter.positionOf(number);
            RecyclerView.LayoutManager lm = list.getLayoutManager();
            if (pos >= 0 && lm instanceof LinearLayoutManager) {
                ((LinearLayoutManager) lm).scrollToPositionWithOffset(pos, dp(4));
            }
        }, 120);
    }

    private void showPlayer() {
        if (playerShown) return;
        playerShown = true;
        playerView.setVisibility(View.VISIBLE);
        playerView.setAlpha(0f);
        playerView.setTranslationY(dp(260));
        playerView.animate().translationY(0f).alpha(1f).setDuration(520)
                .setInterpolator(new OvershootInterpolator(1.1f)).start();
    }

    private void refreshPlayer() {
        if (service == null || !service.hasTrack()) return;
        Hadith h = hadiths.get(service.getIndex());
        playerTitle.setText(h.title);
        playerNarrator.setText(h.narrator);
        boolean playing = service.isPlaying();
        updatePlayIcon(playing);
        adapter.setActive(h.number, playing);
        showPlayer();
        updateProgress();
    }

    private void updatePlayIcon(final boolean playing) {
        final int res = playing ? R.drawable.ic_pause : R.drawable.ic_play;
        if (!iconInitialised || playing == lastPlaying) {
            playIcon.setImageResource(res);
            iconInitialised = true;
            lastPlaying = playing;
            return;
        }
        lastPlaying = playing;
        playIcon.animate().scaleX(0.6f).scaleY(0.6f).setDuration(90).withEndAction(() -> {
            playIcon.setImageResource(res);
            playIcon.animate().scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(new OvershootInterpolator(3f)).start();
        }).start();
    }

    private void updateProgress() {
        if (service == null || !service.hasTrack()) return;
        int duration = service.getDuration();
        int position = service.getPosition();
        timeTotal.setText(format(duration));
        if (!userSeeking) {
            seekBar.setMax(Math.max(duration, 1));
            seekBar.setProgress(position);
            timeCurrent.setText(format(position));
        }
    }

    private static String format(int ms) {
        int totalSeconds = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
