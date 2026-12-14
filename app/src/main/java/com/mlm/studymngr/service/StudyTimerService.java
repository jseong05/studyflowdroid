package com.mlm.studymngr.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.mlm.studymngr.data.AppDatabase;
import com.mlm.studymngr.data.StudyDao;
import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.model.TimeAttackEntity;
import com.mlm.studymngr.model.TimetableEntity;
import com.mlm.studymngr.sync.FirebaseSyncManager;
import com.mlm.studymngr.ui.MainActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class StudyTimerService extends Service {

    public static final String CHANNEL_ID = "studymngr_timer_channel";
    public static final int NOTIF_ID = 1001;

    public static final String ACTION_TOGGLE_SW = "com.mlm.studymngr.TOGGLE_SW";
    public static final String ACTION_STOP_SW = "com.mlm.studymngr.STOP_SW";
    public static final String ACTION_TA_START_PAUSE = "com.mlm.studymngr.TA_START_PAUSE";
    public static final String ACTION_TA_RESET = "com.mlm.studymngr.TA_RESET";
    public static final String ACTION_TA_SET_MIN = "com.mlm.studymngr.TA_SET_MIN";
    public static final String ACTION_TA_FINISH = "com.mlm.studymngr.TA_FINISH";

    public static final String EXTRA_TT_ID = "tt_id";
    public static final String EXTRA_MINUTES = "minutes";
    public static final String EXTRA_TITLE = "title";

    public static final Set<String> activeStopwatchIds = new HashSet<>();
    public static boolean taRunning = false;
    public static int taTargetMinutes = 20;
    public static long taRemainingMs = 20 * 60 * 1000L;
    public static String taTitle = "자유 집중 타임어택";

    private StudyDao dao;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastTickMs = 0L;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            long delta = lastTickMs > 0 ? Math.max(0, now - lastTickMs) : 0;
            lastTickMs = now;

            boolean anyActive = !activeStopwatchIds.isEmpty() || taRunning;
            if (!anyActive) {
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf();
                return;
            }

            for (String id : new HashSet<>(activeStopwatchIds)) {
                TimetableEntity item = dao.getTimetableById(id);
                if (item != null) {
                    item.elapsedMs += delta;
                    dao.updateTimetable(item);
                } else {
                    activeStopwatchIds.remove(id);
                }
            }

            if (delta > 0 && !activeStopwatchIds.isEmpty()) {
                GameStateEntity g = dao.getGameState();
                if (g == null) g = new GameStateEntity();
                g.dailyStudyMs += delta;
                dao.saveGameState(g);
            }

            if (taRunning) {
                taRemainingMs = Math.max(0, taRemainingMs - delta);
                if (taRemainingMs <= 0) {
                    completeTimeAttack("시간 종료");
                }
            }

            updateNotification();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        dao = AppDatabase.getInstance(this).studyDao();
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            String act = intent.getAction();
            if (ACTION_TOGGLE_SW.equals(act)) {
                String id = intent.getStringExtra(EXTRA_TT_ID);
                if (id != null) {
                    if (activeStopwatchIds.contains(id)) activeStopwatchIds.remove(id);
                    else activeStopwatchIds.add(id);
                }
            } else if (ACTION_STOP_SW.equals(act)) {
                String id = intent.getStringExtra(EXTRA_TT_ID);
                if (id != null) activeStopwatchIds.remove(id);
            } else if (ACTION_TA_SET_MIN.equals(act)) {
                taRunning = false;
                taTargetMinutes = Math.max(1, intent.getIntExtra(EXTRA_MINUTES, 20));
                taRemainingMs = taTargetMinutes * 60000L;
            } else if (ACTION_TA_START_PAUSE.equals(act)) {
                String t = intent.getStringExtra(EXTRA_TITLE);
                if (t != null && !t.trim().isEmpty()) taTitle = t.trim();
                taRunning = !taRunning;
            } else if (ACTION_TA_RESET.equals(act)) {
                taRunning = false;
                taRemainingMs = taTargetMinutes * 60000L;
            } else if (ACTION_TA_FINISH.equals(act)) {
                String t = intent.getStringExtra(EXTRA_TITLE);
                if (t != null && !t.trim().isEmpty()) taTitle = t.trim();
                completeTimeAttack("조기 완주");
            }
        }

        if (!activeStopwatchIds.isEmpty() || taRunning) {
            lastTickMs = System.currentTimeMillis();
            startForeground(NOTIF_ID, buildNotification());
            handler.removeCallbacks(tickRunnable);
            handler.post(tickRunnable);
        } else {
            FirebaseSyncManager.pushAutoIfSignedIn(this, dao);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
        return START_STICKY;
    }

    private void completeTimeAttack(String status) {
        taRunning = false;
        long actualMs = Math.max(1000, taTargetMinutes * 60000L - taRemainingMs);
        TimeAttackEntity rec = new TimeAttackEntity();
        rec.id = "ta-" + System.currentTimeMillis();
        rec.title = taTitle;
        rec.targetMinutes = taTargetMinutes;
        rec.actualMs = actualMs;
        rec.status = status;
        rec.completedAt = new SimpleDateFormat("HH:mm", Locale.KOREA).format(new Date());
        dao.upsertTimeAttack(rec);

        GameStateEntity g = dao.getGameState();
        if (g == null) g = new GameStateEntity();
        g.bonusExp += 40;
        g.dailyTaCount += 1;
        g.dailyStudyMs += actualMs;
        dao.saveGameState(g);

        SharedPreferences prefs = getSharedPreferences("studymngr_prefs", MODE_PRIVATE);
        if (prefs.getBoolean("sound_enabled", true)) {
            try {
                ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80);
                tg.startTone(ToneGenerator.TONE_PROP_ACK, 300);
            } catch (Exception ignored) {}
        }
        if (prefs.getBoolean("vibration_enabled", true)) {
            Vibrator vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null) {
                vib.vibrate(VibrationEffect.createOneShot(350, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        }

        taRemainingMs = taTargetMinutes * 60000L;
        FirebaseSyncManager.pushAutoIfSignedIn(this, dao);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "StudyMngr 타이머", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE);
        String text;
        if (taRunning) {
            long sec = taRemainingMs / 1000;
            text = String.format(Locale.KOREA, "타임어택 남은 시간 %02d:%02d", sec / 60, sec % 60);
        } else {
            text = String.format(Locale.KOREA, "시간표 스톱워치 %d개 측정 중", activeStopwatchIds.size());
        }
        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("StudyMngr 집중 모드 실행 중")
            .setContentText(text)
            .setContentIntent(pi)
            .setOngoing(true)
            .build();
    }

    private void updateNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(NOTIF_ID, buildNotification());
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }
}
