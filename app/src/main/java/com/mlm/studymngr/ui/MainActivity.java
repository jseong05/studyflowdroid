package com.mlm.studymngr.ui;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.mlm.studymngr.R;
import com.mlm.studymngr.data.AppDatabase;
import com.mlm.studymngr.sync.FirebaseSyncManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextView tvLiveClock, tvSyncBadge, tvQuote, btnQuickTheme;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy.MM.dd (E) HH:mm:ss", Locale.KOREA);

    private static final String[] QUOTES = {
        "오늘의 작은 집중이 내일의 큰 실력이 됩니다.",
        "완벽함보다 꾸준함이 결국 승리합니다.",
        "지금 10분의 몰입이 하루의 흐름을 바꿉니다.",
        "어제보다 1%만 더 깊게 이해하면 충분합니다.",
        "계획을 세우고 하나씩 지워가는 즐거움을 느껴보세요.",
        "포기하지 않는 속도가 곧 가장 빠른 길입니다."
    };
    private int quoteIdx = 0;
    private int quoteCharIdx = 0;

    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            if (tvLiveClock != null) {
                long ms = (System.currentTimeMillis() % 1000) / 10;
                tvLiveClock.setText(sdf.format(new Date()) + String.format(Locale.US, ".%02d", ms));
            }
            if (tvQuote != null) {
                String q = QUOTES[quoteIdx % QUOTES.length];
                if (quoteCharIdx <= q.length()) {
                    tvQuote.setText(q.substring(0, quoteCharIdx));
                    quoteCharIdx++;
                } else if (quoteCharIdx < q.length() + 35) {
                    quoteCharIdx++;
                } else {
                    quoteIdx = (quoteIdx + 1) % QUOTES.length;
                    quoteCharIdx = 0;
                }
            }
            clockHandler.postDelayed(this, 100);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applySavedTheme();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (Build.VERSION.SDK_INT >= 33 &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
        }

        tvLiveClock = findViewById(R.id.tv_live_clock);
        tvSyncBadge = findViewById(R.id.tv_sync_badge);
        tvQuote = findViewById(R.id.tv_quote);
        btnQuickTheme = findViewById(R.id.btn_quick_theme);

        updateQuickThemeIcon();
        btnQuickTheme.setOnClickListener(v -> {
            boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            int nextMode = isNight ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES;
            getSharedPreferences("studymngr_prefs", MODE_PRIVATE).edit().putInt("night_mode", nextMode).apply();
            AppCompatDelegate.setDefaultNightMode(nextMode);
        });

        refreshSyncBadge();

        FirebaseSyncManager.startRealtimeListener(this, AppDatabase.getInstance(this).studyDao(), () -> runOnUiThread(() -> {
            Fragment cur = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            if (cur != null) cur.onResume();
        }));

        BottomNavigationView bottomNav = findViewById(R.id.bottom_nav);
        bottomNav.setOnItemSelectedListener(item -> {
            Fragment selected;
            int id = item.getItemId();
            if (id == R.id.nav_timeattack) selected = new TimeAttackFragment();
            else if (id == R.id.nav_game) selected = new GameFragment();
            else if (id == R.id.nav_settings) selected = new SettingsFragment();
            else selected = new TimetableFragment();

            getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, selected)
                .commit();
            return true;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_timetable);
        }
    }

    private void updateQuickThemeIcon() {
        if (btnQuickTheme == null) return;
        boolean isNight = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        btnQuickTheme.setText(isNight ? "☀️" : "🌙");
    }

    public void refreshSyncBadge() {
        if (tvSyncBadge == null) return;
        if (FirebaseSyncManager.getCurrentUser(this) != null) {
            tvSyncBadge.setText("☁️ 실시간 동기화 ON");
        } else {
            tvSyncBadge.setText("💾 로컬 Room 모드");
        }
    }

    private void applySavedTheme() {
        SharedPreferences prefs = getSharedPreferences("studymngr_prefs", MODE_PRIVATE);
        int mode = prefs.getInt("night_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    @Override
    protected void onResume() {
        super.onResume();
        clockHandler.post(clockRunnable);
        refreshSyncBadge();
        updateQuickThemeIcon();
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockHandler.removeCallbacks(clockRunnable);
    }
}
