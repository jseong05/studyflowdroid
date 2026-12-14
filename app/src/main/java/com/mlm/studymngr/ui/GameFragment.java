package com.mlm.studymngr.ui;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.mlm.studymngr.R;
import com.mlm.studymngr.data.AppDatabase;
import com.mlm.studymngr.data.StudyDao;
import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.model.SubjectEntity;
import com.mlm.studymngr.model.TimeAttackEntity;
import com.mlm.studymngr.model.TimetableEntity;
import com.mlm.studymngr.sync.FirebaseSyncManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class GameFragment extends Fragment {

    private StudyDao dao;
    private static final String[] PALETTE = {"#6366F1", "#06B6D4", "#10B981", "#F59E0B", "#EC4899"};

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_game, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        dao = AppDatabase.getInstance(requireContext()).studyDao();
        view.findViewById(R.id.btn_add_subject).setOnClickListener(v -> showAddSubjectDialog());
    }

    private void showAddSubjectDialog() {
        EditText et = new EditText(requireContext());
        et.setHint("과목명 (예: [MATH] 미적분)");
        new AlertDialog.Builder(requireContext())
            .setTitle("새 과목 추가")
            .setView(et)
            .setPositiveButton("추가", (d, w) -> {
                String name = et.getText().toString().trim();
                if (name.isEmpty()) return;
                SubjectEntity s = new SubjectEntity();
                s.id = "subj-" + System.currentTimeMillis();
                s.name = name;
                s.colorHex = PALETTE[Math.abs(name.hashCode()) % PALETTE.length];
                dao.upsertSubject(s);
                FirebaseSyncManager.pushAutoIfSignedIn(requireContext(), dao);
                renderAll();
                Toast.makeText(requireContext(), "\"" + name + "\" 과목이 추가되었습니다.", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("취소", null)
            .show();
    }

    @Override
    public void onResume() {
        super.onResume();
        renderAll();
    }

    private void renderAll() {
        View v = getView();
        if (v == null || dao == null) return;

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        GameStateEntity g = dao.getGameState();
        if (g == null) {
            g = new GameStateEntity();
            g.dailyDate = today;
        } else if (!today.equals(g.dailyDate)) {
            g.dailyDate = today;
            g.dailyStudyMs = 0;
            g.dailyTtCompletedCount = 0;
            g.dailyTaCount = 0;
            g.claimedQuestsCsv = "";
            dao.saveGameState(g);
        }

        long totalMs = 0;
        Map<String, Long> bySubject = new HashMap<>();
        for (SubjectEntity s : dao.getAllSubjects()) {
            bySubject.put(s.name, 0L);
        }
        for (TimetableEntity t : dao.getAllTimetables()) {
            totalMs += t.elapsedMs;
            String key = (t.subjectCode != null && !t.subjectCode.isEmpty()) ? t.subjectCode : "기타";
            bySubject.put(key, bySubject.getOrDefault(key, 0L) + t.elapsedMs);
        }
        for (TimeAttackEntity h : dao.getAllTimeAttacks()) {
            totalMs += h.actualMs;
        }

        long totalExp = (totalMs / 60000L) * 10L + g.bonusExp;
        int level = 1;
        long rem = totalExp;
        long needed = 100;
        while (rem >= needed) {
            rem -= needed;
            level++;
            needed = level * 100L;
        }

        int stage = level >= 15 ? 5 : level >= 10 ? 4 : level >= 6 ? 3 : level >= 3 ? 2 : 1;
        String[] stageNames = {"", "1단계 · 신비한 씨앗", "2단계 · 푸른 새싹 묘목", "3단계 · 만개한 지혜나무", "4단계 · 크리스탈 성목", "5단계 · 황금빛 수호수"};
        String rank = level >= 15 ? "그랜드 스칼라" : level >= 10 ? "시간의 마스터" : level >= 6 ? "지식의 연금술사" : level >= 3 ? "집중의 탐험가" : "새싹 학습자";

        ((TextView) v.findViewById(R.id.tv_game_streak)).setText("🔥 " + g.streakCount + "일 연속");
        ((TextView) v.findViewById(R.id.tv_game_rank)).setText(rank);
        ((TextView) v.findViewById(R.id.tv_game_level)).setText("Lv. " + level + " · " + rank);
        ((TextView) v.findViewById(R.id.tv_game_stage)).setText(stageNames[stage]);
        ((PixelPlantView) v.findViewById(R.id.pixel_plant_view)).setStage(stage);
        ((TextView) v.findViewById(R.id.tv_game_exp)).setText(String.format(Locale.KOREA, "누적 %d EXP (%d/%d)", totalExp, rem, needed));
        ((ProgressBar) v.findViewById(R.id.pb_exp)).setProgress((int) Math.min(100, (rem * 100) / needed));

        int barHeight = (int) (8 * getResources().getDisplayMetrics().density);

        // 4 Daily Quests
        LinearLayout llQuests = v.findViewById(R.id.ll_quests);
        llQuests.removeAllViews();
        int dailyMins = (int) (g.dailyStudyMs / 60000L);
        String[][] qData = {
            {"q-30m", "오늘의 워밍업: 30분 공부하기", String.valueOf(dailyMins), "30", "분", "60"},
            {"q-60m", "오늘의 집중 마라톤: 60분 공부하기", String.valueOf(dailyMins), "60", "분", "120"},
            {"q-tt2", "오늘의 계획 실천: 시간표 2개 완료", String.valueOf(g.dailyTtCompletedCount), "2", "개", "100"},
            {"q-ta1", "오늘의 스피드 러너: 타임어택 1회 완주", String.valueOf(g.dailyTaCount), "1", "회", "80"}
        };
        int questDoneCount = 0;
        for (String[] q : qData) {
            int cur = Integer.parseInt(q[2]);
            int target = Integer.parseInt(q[3]);
            boolean done = cur >= target;
            if (done) questDoneCount++;
            if (done && !g.claimedQuestsCsv.contains(q[0])) {
                g.claimedQuestsCsv += (g.claimedQuestsCsv.isEmpty() ? "" : ",") + q[0];
                g.bonusExp += Long.parseLong(q[5]);
                if (!today.equals(g.lastStreakDate)) {
                    g.streakCount += 1;
                    g.lastStreakDate = today;
                }
                dao.saveGameState(g);
            }
            TextView qTv = new TextView(requireContext());
            qTv.setPadding(0, 10, 0, 4);
            qTv.setTextColor(ContextCompat.getColor(requireContext(), done ? R.color.accent_emerald : R.color.text_primary));
            qTv.setText(String.format(Locale.KOREA, "%s %s (%d/%d%s · +%s EXP)", done ? "✅" : "⬜", q[1], Math.min(cur, target), target, q[4], q[5]));
            ProgressBar qPb = new ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal);
            qPb.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barHeight));
            qPb.setProgressDrawable(ContextCompat.getDrawable(requireContext(), R.drawable.progress_bar_gradient));
            qPb.setMax(target);
            qPb.setProgress(Math.min(cur, target));
            llQuests.addView(qTv);
            llQuests.addView(qPb);
        }
        ((TextView) v.findViewById(R.id.tv_quest_summary)).setText(questDoneCount + " / 4 완료");

        // Subject Mini-Graph + Stacked Bar
        SubjectStackedBarView stackedBar = v.findViewById(R.id.stacked_subject_bar);
        List<SubjectStackedBarView.Segment> segs = new ArrayList<>();
        LinearLayout llSubj = v.findViewById(R.id.ll_subject_graph);
        llSubj.removeAllViews();
        if (bySubject.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("과목이나 시간표를 추가하면 비율 그래프가 표시됩니다.");
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            llSubj.addView(empty);
        } else {
            long denom = Math.max(1L, totalMs);
            for (Map.Entry<String, Long> e : bySubject.entrySet()) {
                int color = Color.parseColor(PALETTE[Math.abs(e.getKey().hashCode()) % PALETTE.length]);
                float frac = totalMs > 0 ? (float) e.getValue() / (float) denom : 0f;
                if (frac > 0f) segs.add(new SubjectStackedBarView.Segment(frac, color));

                int pct = totalMs > 0 ? (int) ((e.getValue() * 100) / denom) : 0;
                TextView stv = new TextView(requireContext());
                stv.setPadding(0, 10, 0, 4);
                stv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
                stv.setText(String.format(Locale.KOREA, "● %s — %d분 (%d%%)", e.getKey(), e.getValue() / 60000L, pct));
                ProgressBar spb = new ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal);
                spb.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barHeight));
                spb.setProgressDrawable(ContextCompat.getDrawable(requireContext(), R.drawable.progress_bar_gradient));
                spb.setMax(100);
                spb.setProgress(pct);
                llSubj.addView(stv);
                llSubj.addView(spb);
            }
        }
        if (stackedBar != null) stackedBar.setSegments(segs);
    }
}
