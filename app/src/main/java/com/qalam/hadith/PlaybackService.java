package com.qalam.hadith;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import java.util.List;

/** خدمة تشغيل الصوت في الخلفية (MediaPlayer) مع إشعار تحكم. */
public class PlaybackService extends Service implements AudioManager.OnAudioFocusChangeListener {

    public static final String ACTION_TOGGLE = "com.qalam.hadith.action.TOGGLE";
    public static final String ACTION_REWIND = "com.qalam.hadith.action.REWIND";
    public static final String ACTION_FORWARD = "com.qalam.hadith.action.FORWARD";
    public static final String ACTION_STOP = "com.qalam.hadith.action.STOP";

    private static final String CHANNEL_ID = "playback";
    private static final int NOTIFICATION_ID = 1;
    private static final int SKIP_MS = 10_000;

    public interface Listener {
        void onPlaybackChanged();
    }

    public class LocalBinder extends Binder {
        public PlaybackService getService() {
            return PlaybackService.this;
        }
    }

    private final IBinder binder = new LocalBinder();
    private List<Hadith> hadiths;
    private MediaPlayer player;
    private int index = -1;
    private boolean completed;
    private boolean resumeOnFocusGain;
    private Listener listener;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private AudioAttributes attributes;

    @Override
    public void onCreate() {
        super.onCreate();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        hadiths = HadithRepository.load(this);
        attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build();
        createChannel();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (action == null) {
            startForegroundCompat(buildNotification());
            return START_NOT_STICKY;
        }
        if (player == null && !ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        switch (action) {
            case ACTION_TOGGLE:
                toggle();
                break;
            case ACTION_REWIND:
                seekBy(-SKIP_MS);
                break;
            case ACTION_FORWARD:
                seekBy(SKIP_MS);
                break;
            case ACTION_STOP:
                stopPlayback();
                break;
            default:
                break;
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        releasePlayer();
        abandonFocus();
        super.onDestroy();
    }

    // ----------------------------------------------------------------- واجهة التحكم

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void play(int idx) {
        if (idx < 0 || idx >= hadiths.size()) return;
        if (idx == index && player != null) {
            if (completed) {
                player.seekTo(0);
                completed = false;
            }
            if (!player.isPlaying() && requestFocus()) player.start();
            changed();
            return;
        }
        releasePlayer();
        Hadith h = hadiths.get(idx);
        if (h.rawRes == 0) return;
        MediaPlayer mp = MediaPlayer.create(this, h.rawRes, attributes, audioManager.generateAudioSessionId());
        if (mp == null) return;
        mp.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
        mp.setOnCompletionListener(m -> {
            completed = true;
            abandonFocus();
            changed();
        });
        mp.setOnErrorListener((m, what, extra) -> {
            releasePlayer();
            changed();
            return true;
        });
        player = mp;
        index = idx;
        completed = false;
        if (requestFocus()) mp.start();
        changed();
    }

    public void toggle() {
        if (player == null) return;
        try {
            if (player.isPlaying()) {
                player.pause();
            } else {
                if (completed) {
                    player.seekTo(0);
                    completed = false;
                }
                if (requestFocus()) player.start();
            }
        } catch (IllegalStateException ignored) {
        }
        changed();
    }

    public void seekBy(int deltaMs) {
        if (player == null) return;
        int target = Math.max(0, Math.min(getDuration(), getPosition() + deltaMs));
        seekTo(target);
    }

    public void seekTo(int ms) {
        if (player == null) return;
        try {
            player.seekTo(ms);
            if (completed && ms < getDuration()) completed = false;
        } catch (IllegalStateException ignored) {
        }
        changed();
    }

    public void stopPlayback() {
        releasePlayer();
        abandonFocus();
        stopForeground(Service.STOP_FOREGROUND_REMOVE);
        changed();
        stopSelf();
    }

    public boolean hasTrack() {
        return player != null && index >= 0;
    }

    public int getIndex() {
        return index;
    }

    public boolean isPlaying() {
        try {
            return player != null && player.isPlaying();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public int getPosition() {
        try {
            return player == null ? 0 : player.getCurrentPosition();
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    public int getDuration() {
        try {
            return player == null ? 0 : player.getDuration();
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    // ----------------------------------------------------------------- داخلي

    private void releasePlayer() {
        if (player != null) {
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
        index = -1;
        completed = false;
    }

    private void changed() {
        if (hasTrack()) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification());
        }
        if (listener != null) listener.onPlaybackChanged();
    }

    @SuppressWarnings("deprecation")
    private boolean requestFocus() {
        if (Build.VERSION.SDK_INT >= 26) {
            if (focusRequest == null) {
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(attributes)
                        .setOnAudioFocusChangeListener(this)
                        .build();
            }
            return audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        return audioManager.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @SuppressWarnings("deprecation")
    private void abandonFocus() {
        if (audioManager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            if (focusRequest != null) audioManager.abandonAudioFocusRequest(focusRequest);
        } else {
            audioManager.abandonAudioFocus(this);
        }
    }

    @Override
    public void onAudioFocusChange(int focusChange) {
        if (player == null) return;
        try {
            switch (focusChange) {
                case AudioManager.AUDIOFOCUS_LOSS:
                    resumeOnFocusGain = false;
                    if (player.isPlaying()) player.pause();
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                    resumeOnFocusGain = player.isPlaying();
                    if (player.isPlaying()) player.pause();
                    break;
                case AudioManager.AUDIOFOCUS_GAIN:
                    if (resumeOnFocusGain && !completed) player.start();
                    resumeOnFocusGain = false;
                    break;
                default:
                    break;
            }
        } catch (IllegalStateException ignored) {
        }
        changed();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private PendingIntent servicePendingIntent(String action, int requestCode) {
        Intent intent = new Intent(this, PlaybackService.class).setAction(action);
        return PendingIntent.getService(this, requestCode, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification.Action action(int iconRes, String title, String action, int requestCode) {
        return new Notification.Action.Builder(
                Icon.createWithResource(this, iconRes), title, servicePendingIntent(action, requestCode)).build();
    }

    @SuppressWarnings("deprecation")
    private Notification buildNotification() {
        String title = getString(R.string.app_name);
        String text = "";
        if (index >= 0 && index < hadiths.size()) {
            Hadith h = hadiths.get(index);
            title = h.title;
            text = h.narrator;
        }
        boolean playing = isPlaying();
        Intent open = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(content)
                .setOnlyAlertOnce(true)
                .setOngoing(playing)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(getColor(R.color.accent));
        b.addAction(action(R.drawable.ic_replay10, getString(R.string.cd_rewind), ACTION_REWIND, 1));
        b.addAction(action(playing ? R.drawable.ic_pause : R.drawable.ic_play,
                getString(R.string.cd_play), ACTION_TOGGLE, 2));
        b.addAction(action(R.drawable.ic_forward10, getString(R.string.cd_forward), ACTION_FORWARD, 3));
        b.addAction(action(R.drawable.ic_close, getString(R.string.cd_stop), ACTION_STOP, 4));
        b.setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2));
        return b.build();
    }
}
