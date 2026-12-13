package com.mlm.studymngr.ui;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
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

    private TextView tvLiveClock, tvSyncBadge;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy.MM.dd (E) HH:mm:ss", Locale.KOREA);

    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            if (tvLiveClock != null) tvLiveClock.setText(sdf.format(new Date()));
            clockHandler.postDelayed(this, 1000);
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
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockHandler.removeCallbacks(clockRunnable);
    }
}
