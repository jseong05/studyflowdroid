package com.mlm.studymngr.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.mlm.studymngr.R;
import com.mlm.studymngr.data.AppDatabase;
import com.mlm.studymngr.data.StudyDao;
import com.mlm.studymngr.model.SubjectEntity;
import com.mlm.studymngr.model.TimeAttackEntity;
import com.mlm.studymngr.service.StudyTimerService;
import com.mlm.studymngr.sync.FirebaseSyncManager;

import java.util.List;
import java.util.Locale;

public class TimeAttackFragment extends Fragment {

    private StudyDao dao;
    private EditText etTitle, etCustom;
    private TextView tvTimer, tvStatus, tvTargetLabel, tvHistoryCount;
    private TimeAttackRingView ringView;
    private MaterialButton btnStart;
    private LinearLayout llHistory, llSubjectChips;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable syncUiRunnable = new Runnable() {
        @Override
        public void run() {
            updateTimerUI();
            handler.postDelayed(this, 250);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_timeattack, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        dao = AppDatabase.getInstance(requireContext()).studyDao();
        etTitle = view.findViewById(R.id.et_ta_title);
        etCustom = view.findViewById(R.id.et_ta_custom);
        tvTimer = view.findViewById(R.id.tv_ta_timer);
        tvStatus = view.findViewById(R.id.tv_ta_status);
        tvTargetLabel = view.findViewById(R.id.tv_ta_target_label);
        tvHistoryCount = view.findViewById(R.id.tv_ta_history_count);
        ringView = view.findViewById(R.id.ta_ring_view);
        btnStart = view.findViewById(R.id.btn_ta_start);
        llHistory = view.findViewById(R.id.ll_ta_history);
        llSubjectChips = view.findViewById(R.id.ll_ta_subject_chips);

        view.findViewById(R.id.btn_ta_10).setOnClickListener(v -> sendPreset(10));
        view.findViewById(R.id.btn_ta_20).setOnClickListener(v -> sendPreset(20));
        view.findViewById(R.id.btn_ta_30).setOnClickListener(v -> sendPreset(30));
        view.findViewById(R.id.btn_ta_50).setOnClickListener(v -> sendPreset(50));

        view.findViewById(R.id.btn_ta_apply_custom).setOnClickListener(v -> {
            try {
                int m = Math.max(1, Math.min(180, Integer.parseInt(etCustom.getText().toString().trim())));
                sendPreset(m);
            } catch (Exception e) {
                Toast.makeText(requireContext(), "1~180 사이의 분을 입력하세요.", Toast.LENGTH_SHORT).show();
            }
        });

        btnStart.setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), StudyTimerService.class);
            i.setAction(StudyTimerService.ACTION_TA_START_PAUSE);
            i.putExtra(StudyTimerService.EXTRA_TITLE, etTitle.getText().toString());
            ContextCompat.startForegroundService(requireContext(), i);
            handler.postDelayed(this::updateTimerUI, 100);
        });

        view.findViewById(R.id.btn_ta_reset).setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), StudyTimerService.class);
            i.setAction(StudyTimerService.ACTION_TA_RESET);
            ContextCompat.startForegroundService(requireContext(), i);
            handler.postDelayed(this::updateTimerUI, 100);
        });

        view.findViewById(R.id.btn_ta_finish).setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), StudyTimerService.class);
            i.setAction(StudyTimerService.ACTION_TA_FINISH);
            i.putExtra(StudyTimerService.EXTRA_TITLE, etTitle.getText().toString());
            ContextCompat.startForegroundService(requireContext(), i);
            handler.postDelayed(() -> {
                updateTimerUI();
                renderHistory();
            }, 250);
        });
    }

    private void renderSubjectChips() {
        if (llSubjectChips == null || dao == null) return;
        llSubjectChips.removeAllViews();
        for (SubjectEntity s : dao.getAllSubjects()) {
            MaterialButton chip = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            chip.setText(s.name);
            chip.setTextSize(11f);
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.btn_outline_text));
            chip.setOnClickListener(v -> etTitle.setText(s.name + " 타임어택"));
            llSubjectChips.addView(chip);
        }
    }

    private void sendPreset(int mins) {
        etCustom.setText(String.valueOf(mins));
        Intent i = new Intent(requireContext(), StudyTimerService.class);
        i.setAction(StudyTimerService.ACTION_TA_SET_MIN);
        i.putExtra(StudyTimerService.EXTRA_MINUTES, mins);
        ContextCompat.startForegroundService(requireContext(), i);
        handler.postDelayed(this::updateTimerUI, 100);
    }

    private void updateTimerUI() {
        long rem = StudyTimerService.taRemainingMs;
        long total = StudyTimerService.taTargetMinutes * 60000L;
        long mins = rem / 60000;
        long secs = (rem % 60000) / 1000;
        long centis = (rem % 1000) / 10;
        tvTimer.setText(String.format(Locale.US, "%02d:%02d.%02d", mins, secs, centis));
        if (tvTargetLabel != null) {
            tvTargetLabel.setText("목표 " + StudyTimerService.taTargetMinutes + "분");
        }
        if (ringView != null) {
            ringView.setProgressFraction(total > 0 ? (float) rem / total : 0f);
        }
        if (tvStatus != null) {
            if (StudyTimerService.taRunning) {
                tvStatus.setText("집중 진행 중");
                tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_emerald));
            } else if (rem < total && rem > 0) {
                tvStatus.setText("일시정지");
                tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_indigo));
            } else {
                tvStatus.setText("대기 중");
                tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_cyan));
            }
        }
        btnStart.setText(StudyTimerService.taRunning ? "일시정지" : "시작");
    }

    private void renderHistory() {
        llHistory.removeAllViews();
        List<TimeAttackEntity> list = dao.getAllTimeAttacks();
        if (tvHistoryCount != null) {
            tvHistoryCount.setText(list.size() + "건");
        }
        if (list.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("아직 완료된 타임어택 기록이 없습니다.");
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            llHistory.addView(empty);
            return;
        }
        for (TimeAttackEntity h : list) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, 8, 0, 8);
            TextView tv = new TextView(requireContext());
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            tv.setText(String.format(Locale.KOREA, "• %s (%s · %s)", h.title, h.status, h.completedAt));
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            MaterialButton del = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            del.setText("삭제");
            del.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_rose));
            del.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setTitle("기록 삭제")
                .setMessage("\"" + h.title + "\" 기록을 삭제할까요?")
                .setPositiveButton("삭제", (d, w) -> {
                    dao.deleteTimeAttack(h);
                    FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                    renderHistory();
                })
                .setNegativeButton("취소", null)
                .show());
            row.addView(tv);
            row.addView(del);
            llHistory.addView(row);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        handler.post(syncUiRunnable);
        renderSubjectChips();
        renderHistory();
    }

    @Override
    public void onPause() {
        super.onPause();
        handler.removeCallbacks(syncUiRunnable);
    }
}
