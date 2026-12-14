package com.mlm.studymngr.ui;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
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
import android.widget.HorizontalScrollView;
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
import com.mlm.studymngr.model.SubjectEntity;
import com.mlm.studymngr.model.TimetableEntity;
import com.mlm.studymngr.service.StudyTimerService;
import com.mlm.studymngr.sync.FirebaseSyncManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TimetableFragment extends Fragment {

    private StudyDao dao;
    private TextView tvSummary, tvEmpty;
    private MaterialButton btnDatePick;
    private RecyclerView rvTimetable;
    private TimetableAdapter adapter;
    private String selectedDate;
    private final SimpleDateFormat ymdFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat displayDateFormat = new SimpleDateFormat("yyyy.MM.dd (E)", Locale.KOREA);
    private static final String[] PALETTE = {"#6366F1", "#06B6D4", "#10B981", "#F59E0B", "#EC4899"};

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
        selectedDate = ymdFormat.format(new Date());

        tvSummary = view.findViewById(R.id.tv_tt_summary);
        tvEmpty = view.findViewById(R.id.tv_tt_empty);
        btnDatePick = view.findViewById(R.id.btn_date_pick);
        rvTimetable = view.findViewById(R.id.rv_timetable);
        rvTimetable.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TimetableAdapter();
        rvTimetable.setAdapter(adapter);

        view.findViewById(R.id.btn_date_prev).setOnClickListener(v -> shiftDate(-1));
        view.findViewById(R.id.btn_date_next).setOnClickListener(v -> shiftDate(1));
        view.findViewById(R.id.btn_date_today).setOnClickListener(v -> {
            selectedDate = ymdFormat.format(new Date());
            loadList();
        });
        btnDatePick.setOnClickListener(v -> openDatePicker());

        view.findViewById(R.id.btn_add_timetable).setOnClickListener(v -> showTimetableDialog(null));
        view.findViewById(R.id.fab_add_tt).setOnClickListener(v -> showTimetableDialog(null));

        view.findViewById(R.id.btn_clear_tt).setOnClickListener(v -> {
            if (adapter.items.isEmpty()) return;
            new AlertDialog.Builder(requireContext())
                .setTitle("날짜 시간표 비우기")
                .setMessage(selectedDate + " 날짜의 시간표 항목을 모두 삭제할까요?")
                .setPositiveButton("모두 삭제", (d, w) -> {
                    for (TimetableEntity item : adapter.items) {
                        StudyTimerService.activeStopwatchIds.remove(item.id);
                        dao.deleteTimetable(item);
                    }
                    FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                    loadList();
                })
                .setNegativeButton("취소", null)
                .show();
        });
        loadList();
    }

    private void shiftDate(int deltaDays) {
        Calendar cal = Calendar.getInstance();
        try {
            Date d = ymdFormat.parse(selectedDate);
            if (d != null) cal.setTime(d);
        } catch (Exception ignored) {}
        cal.add(Calendar.DAY_OF_MONTH, deltaDays);
        selectedDate = ymdFormat.format(cal.getTime());
        loadList();
    }

    private void openDatePicker() {
        Calendar cal = Calendar.getInstance();
        try {
            Date d = ymdFormat.parse(selectedDate);
            if (d != null) cal.setTime(d);
        } catch (Exception ignored) {}
        new DatePickerDialog(requireContext(), (dp, y, m, day) -> {
            cal.set(y, m, day);
            selectedDate = ymdFormat.format(cal.getTime());
            loadList();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDateHeader() {
        String today = ymdFormat.format(new Date());
        String label = selectedDate;
        try {
            Date d = ymdFormat.parse(selectedDate);
            if (d != null) label = displayDateFormat.format(d);
        } catch (Exception ignored) {}
        if (today.equals(selectedDate)) {
            label += " · 오늘";
        }
        btnDatePick.setText(label);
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
        updateDateHeader();
        String today = ymdFormat.format(new Date());
        List<TimetableEntity> all = dao.getAllTimetables();
        List<TimetableEntity> filtered = new ArrayList<>();
        int done = 0;
        for (TimetableEntity t : all) {
            String itemDate = (t.date != null && !t.date.isEmpty()) ? t.date : today;
            if (selectedDate.equals(itemDate)) {
                filtered.add(t);
                if (t.completed) done++;
            }
        }
        adapter.setItems(filtered);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        String prefix = today.equals(selectedDate) ? "오늘의 시간표" : (selectedDate + " 시간표");
        tvSummary.setText(String.format(Locale.KOREA, "%s (%d / %d 완료)", prefix, done, filtered.size()));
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

        LinearLayout timeRow = new LinearLayout(requireContext());
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton btnStartPick = new MaterialButton(requireContext());
        btnStartPick.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        MaterialButton btnEndPick = new MaterialButton(requireContext());
        btnEndPick.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        timeRow.addView(btnStartPick);
        timeRow.addView(btnEndPick);

        EditText etTargetMin = new EditText(requireContext());
        etTargetMin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etTargetMin.setHint("목표 학습 시간 (분)");

        Runnable syncTimeText = () -> {
            btnStartPick.setText(String.format(Locale.US, "시작 %02d:%02d", startHM[0], startHM[1]));
            btnEndPick.setText(String.format(Locale.US, "종료 %02d:%02d", endHM[0], endHM[1]));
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

        HorizontalScrollView hsvChips = new HorizontalScrollView(requireContext());
        LinearLayout chipRow = new LinearLayout(requireContext());
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(0, 8, 0, 8);
        hsvChips.addView(chipRow);

        Runnable renderChips = new Runnable() {
            @Override
            public void run() {
                chipRow.removeAllViews();
                for (SubjectEntity s : dao.getAllSubjects()) {
                    MaterialButton chip = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                    chip.setText(s.name);
                    chip.setTextSize(11f);
                    chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.btn_outline_text));
                    chip.setOnClickListener(v -> etSubject.setText(s.name));
                    chipRow.addView(chip);
                }
                MaterialButton btnQuickSubj = new MaterialButton(requireContext());
                btnQuickSubj.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), R.color.btn_tonal_bg));
                btnQuickSubj.setTextColor(ContextCompat.getColor(requireContext(), R.color.btn_tonal_text));
                btnQuickSubj.setText("+ 과목");
                btnQuickSubj.setTextSize(11f);
                btnQuickSubj.setOnClickListener(v -> {
                    EditText etNew = new EditText(requireContext());
                    etNew.setHint("새 과목명");
                    new AlertDialog.Builder(requireContext())
                        .setTitle("빠른 과목 추가")
                        .setView(etNew)
                        .setPositiveButton("추가", (d, w) -> {
                            String nm = etNew.getText().toString().trim();
                            if (nm.isEmpty()) return;
                            SubjectEntity ns = new SubjectEntity();
                            ns.id = "subj-" + System.currentTimeMillis();
                            ns.name = nm;
                            ns.colorHex = PALETTE[Math.abs(nm.hashCode()) % PALETTE.length];
                            dao.upsertSubject(ns);
                            etSubject.setText(nm);
                            FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                            this.run();
                        })
                        .setNegativeButton("취소", null)
                        .show();
                });
                chipRow.addView(btnQuickSubj);
            }
        };
        renderChips.run();

        EditText etDetails = new EditText(requireContext());
        etDetails.setHint("상세 내용");
        if (existing != null) etDetails.setText(existing.details);

        layout.addView(timeRow);
        layout.addView(hsvChips);
        layout.addView(etSubject);
        layout.addView(etDetails);
        layout.addView(etTargetMin);

        new AlertDialog.Builder(requireContext())
            .setTitle(existing == null ? ("새 시간표 등록 (" + selectedDate + ")") : "시간표 수정")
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
                            if (existing.date == null || existing.date.isEmpty()) {
                                existing.date = selectedDate;
                            }
                            dao.updateTimetable(existing);
                            FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                            loadList();
                        })
                        .setNegativeButton("취소", null)
                        .show();
                } else {
                    TimetableEntity item = new TimetableEntity();
                    item.id = "tt-" + System.currentTimeMillis();
                    item.date = selectedDate;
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
