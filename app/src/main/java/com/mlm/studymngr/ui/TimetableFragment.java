package com.mlm.studymngr.ui;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.mlm.studymngr.R;
import com.mlm.studymngr.data.AppDatabase;
import com.mlm.studymngr.data.StudyDao;
import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.model.TimetableEntity;
import com.mlm.studymngr.service.StudyTimerService;
import com.mlm.studymngr.sync.FirebaseSyncManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TimetableFragment extends Fragment {

    private StudyDao dao;
    private TextView tvSummary;
    private RecyclerView rvTimetable;
    private TimetableAdapter adapter;
    private final Handler uiRefreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable uiRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (!StudyTimerService.activeStopwatchIds.isEmpty()) {
                loadList();
            }
            uiRefreshHandler.postDelayed(this, 500);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_timetable, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        dao = AppDatabase.getInstance(requireContext()).studyDao();
        tvSummary = view.findViewById(R.id.tv_tt_summary);
        rvTimetable = view.findViewById(R.id.rv_timetable);
        rvTimetable.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TimetableAdapter();
        rvTimetable.setAdapter(adapter);

        view.findViewById(R.id.btn_add_timetable).setOnClickListener(v -> showTimetableDialog(null));
        view.findViewById(R.id.btn_clear_tt).setOnClickListener(v -> {
            if (adapter.items.isEmpty()) return;
            new AlertDialog.Builder(requireContext())
                .setTitle("시간표 목록 비우기")
                .setMessage("모든 시간표 항목을 삭제할까요?")
                .setPositiveButton("모두 삭제", (d, w) -> {
                    StudyTimerService.activeStopwatchIds.clear();
                    dao.clearTimetables();
                    FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                    loadList();
                })
                .setNegativeButton("취소", null)
                .show();
        });
        loadList();
    }

    @Override
    public void onResume() {
        super.onResume();
        uiRefreshHandler.post(uiRefreshRunnable);
        loadList();
    }

    @Override
    public void onPause() {
        super.onPause();
        uiRefreshHandler.removeCallbacks(uiRefreshRunnable);
    }

    private void loadList() {
        if (dao == null) return;
        List<TimetableEntity> list = dao.getAllTimetables();
        adapter.setItems(list);
        int done = 0;
        for (TimetableEntity t : list) if (t.completed) done++;
        tvSummary.setText(String.format(Locale.KOREA, "오늘의 시간표 (%d / %d 완료)", done, list.size()));
    }

    private void showTimetableDialog(@Nullable TimetableEntity existing) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        final int[] startHM = {9, 0};
        final int[] endHM = {10, 30};
        if (existing != null && existing.timeRange != null && existing.timeRange.contains("-")) {
            try {
                String[] parts = existing.timeRange.split("-");
                String[] s = parts[0].trim().split(":");
                String[] e = parts[1].trim().split(":");
                startHM[0] = Integer.parseInt(s[0]); startHM[1] = Integer.parseInt(s[1]);
                endHM[0] = Integer.parseInt(e[0]); endHM[1] = Integer.parseInt(e[1]);
            } catch (Exception ignored) {}
        }

        MaterialButton btnStartPick = new MaterialButton(requireContext());
        MaterialButton btnEndPick = new MaterialButton(requireContext());
        EditText etTargetMin = new EditText(requireContext());
        etTargetMin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        Runnable syncTimeText = () -> {
            btnStartPick.setText(String.format(Locale.US, "시작: %02d:%02d", startHM[0], startHM[1]));
            btnEndPick.setText(String.format(Locale.US, "종료: %02d:%02d", endHM[0], endHM[1]));
            int diff = (endHM[0] * 60 + endHM[1]) - (startHM[0] * 60 + startHM[1]);
            if (diff <= 0) diff += 24 * 60;
            etTargetMin.setText(String.valueOf(diff));
        };
        syncTimeText.run();
        if (existing != null) etTargetMin.setText(String.valueOf(existing.targetMinutes));

        btnStartPick.setOnClickListener(v -> new TimePickerDialog(requireContext(), (tp, h, m) -> {
            startHM[0] = h; startHM[1] = m;
            syncTimeText.run();
        }, startHM[0], startHM[1], true).show());

        btnEndPick.setOnClickListener(v -> new TimePickerDialog(requireContext(), (tp, h, m) -> {
            endHM[0] = h; endHM[1] = m;
            syncTimeText.run();
        }, endHM[0], endHM[1], true).show());

        EditText etSubject = new EditText(requireContext());
        etSubject.setHint("과목명 / 코드 (예: [CS101] 알고리즘)");
        if (existing != null) etSubject.setText(existing.subjectCode);

        EditText etDetails = new EditText(requireContext());
        etDetails.setHint("상세 내용");
        if (existing != null) etDetails.setText(existing.details);

        layout.addView(btnStartPick);
        layout.addView(btnEndPick);
        layout.addView(etSubject);
        layout.addView(etDetails);
        layout.addView(etTargetMin);

        new AlertDialog.Builder(requireContext())
            .setTitle(existing == null ? "새 시간표 등록" : "시간표 수정")
            .setView(layout)
            .setPositiveButton("저장", (d, w) -> {
                String subj = etSubject.getText().toString().trim();
                if (subj.isEmpty()) return;
                String range = String.format(Locale.US, "%02d:%02d - %02d:%02d", startHM[0], startHM[1], endHM[0], endHM[1]);
                int target = 60;
                try { target = Math.max(1, Integer.parseInt(etTargetMin.getText().toString().trim())); } catch (Exception ignored) {}
                String det = etDetails.getText().toString().trim();

                if (existing != null) {
                    int finalTarget = target;
                    new AlertDialog.Builder(requireContext())
                        .setTitle("수정 저장 확인")
                        .setMessage("\"" + subj + "\" (" + range + ") 내용으로 수정할까요?")
                        .setPositiveButton("수정 저장", (d2, w2) -> {
                            existing.timeRange = range;
                            existing.subjectCode = subj;
                            existing.details = det;
                            existing.targetMinutes = finalTarget;
                            dao.updateTimetable(existing);
                            FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                            loadList();
                        })
                        .setNegativeButton("취소", null)
                        .show();
                } else {
                    TimetableEntity item = new TimetableEntity();
                    item.id = "tt-" + System.currentTimeMillis();
                    item.timeRange = range;
                    item.subjectCode = subj;
                    item.details = det;
                    item.targetMinutes = target;
                    dao.upsertTimetable(item);
                    FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                    loadList();
                }
            })
            .setNegativeButton("취소", null)
            .show();
    }

    private String formatHMS(long ms) {
        long sec = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60);
    }

    class TimetableAdapter extends RecyclerView.Adapter<TimetableAdapter.VH> {
        List<TimetableEntity> items = new ArrayList<>();

        void setItems(List<TimetableEntity> list) {
            this.items = list != null ? list : new ArrayList<>();
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_timetable, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            TimetableEntity t = items.get(position);
            h.tvTimeRange.setText(String.format(Locale.KOREA, "%s · 목표 %d분", t.timeRange, t.targetMinutes));
            h.tvSubject.setText(t.subjectCode);
            h.tvDetails.setText(t.details);
            h.tvElapsed.setText(formatHMS(t.elapsedMs));
            int pct = t.targetMinutes > 0 ? (int) Math.min(100, (t.elapsedMs * 100) / (t.targetMinutes * 60000L)) : 0;
            h.pbProgress.setProgress(pct);

            h.cbDone.setOnCheckedChangeListener(null);
            h.cbDone.setChecked(t.completed);
            h.cbDone.setOnCheckedChangeListener((btn, isChecked) -> {
                t.completed = isChecked;
                if (isChecked && !t.rewarded) {
                    t.rewarded = true;
                    GameStateEntity g = dao.getGameState();
                    if (g == null) g = new GameStateEntity();
                    g.bonusExp += 50;
                    g.dailyTtCompletedCount += 1;
                    dao.saveGameState(g);
                    Toast.makeText(requireContext(), "+50 EXP 획득!", Toast.LENGTH_SHORT).show();
                }
                if (isChecked && StudyTimerService.activeStopwatchIds.contains(t.id)) {
                    Intent stop = new Intent(requireContext(), StudyTimerService.class);
                    stop.setAction(StudyTimerService.ACTION_STOP_SW);
                    stop.putExtra(StudyTimerService.EXTRA_TT_ID, t.id);
                    ContextCompat.startForegroundService(requireContext(), stop);
                }
                dao.updateTimetable(t);
                FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                loadList();
            });

            boolean running = StudyTimerService.activeStopwatchIds.contains(t.id);
            h.btnSwToggle.setText(running ? "정지" : "시작");
            h.btnSwToggle.setOnClickListener(v -> {
                Intent i = new Intent(requireContext(), StudyTimerService.class);
                i.setAction(StudyTimerService.ACTION_TOGGLE_SW);
                i.putExtra(StudyTimerService.EXTRA_TT_ID, t.id);
                ContextCompat.startForegroundService(requireContext(), i);
                uiRefreshHandler.postDelayed(() -> loadList(), 150);
            });

            h.btnEdit.setOnClickListener(v -> showTimetableDialog(t));

            h.btnDelete.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setTitle("시간표 삭제")
                .setMessage("\"" + t.subjectCode + "\" 항목을 삭제할까요?")
                .setPositiveButton("삭제", (d, w) -> {
                    StudyTimerService.activeStopwatchIds.remove(t.id);
                    dao.deleteTimetable(t);
                    FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                    loadList();
                })
                .setNegativeButton("취소", null)
                .show());
        }

        @Override
        public int getItemCount() { return items.size(); }

        class VH extends RecyclerView.ViewHolder {
            CheckBox cbDone;
            TextView tvTimeRange, tvSubject, tvDetails, tvElapsed;
            ProgressBar pbProgress;
            MaterialButton btnSwToggle, btnEdit, btnDelete;

            VH(@NonNull View v) {
                super(v);
                cbDone = v.findViewById(R.id.cb_done);
                tvTimeRange = v.findViewById(R.id.tv_time_range);
                tvSubject = v.findViewById(R.id.tv_subject);
                tvDetails = v.findViewById(R.id.tv_details);
                tvElapsed = v.findViewById(R.id.tv_elapsed);
                pbProgress = v.findViewById(R.id.pb_tt_progress);
                btnSwToggle = v.findViewById(R.id.btn_sw_toggle);
                btnEdit = v.findViewById(R.id.btn_edit_tt);
                btnDelete = v.findViewById(R.id.btn_delete_tt);
            }
        }
    }
}
