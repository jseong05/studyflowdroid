package com.mlm.studymngr.sync;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.mlm.studymngr.data.StudyDao;
import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.model.SubjectEntity;
import com.mlm.studymngr.model.TimeAttackEntity;
import com.mlm.studymngr.model.TimetableEntity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class FirebaseSyncManager {

    public interface SyncCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    public interface RealtimeUpdateListener {
        void onRemoteSynced();
    }

    private static ListenerRegistration activeListener;
    private static long lastLocalPushTs = 0L;

    public static boolean isFirebaseConfigured(Context context) {
        return !FirebaseApp.getApps(context).isEmpty();
    }

    public static FirebaseUser getCurrentUser(Context context) {
        if (!isFirebaseConfigured(context)) return null;
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    public static void startRealtimeListener(Context context, StudyDao dao, RealtimeUpdateListener onUpdate) {
        stopRealtimeListener();
        if (!isFirebaseConfigured(context)) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        activeListener = FirebaseFirestore.getInstance()
            .collection("users").document(user.getUid())
            .addSnapshotListener((doc, err) -> {
                if (err != null || doc == null || !doc.exists()) return;
                Object updatedObj = doc.get("updatedAt");
                long remoteTs = updatedObj instanceof Number ? ((Number) updatedObj).longValue() : 0L;
                if (remoteTs <= lastLocalPushTs) return;

                applySnapshotToRoom(dao, doc.getData());
                if (onUpdate != null) onUpdate.onRemoteSynced();
            });
    }

    public static void stopRealtimeListener() {
        if (activeListener != null) {
            activeListener.remove();
            activeListener = null;
        }
    }

    public static void pushAutoIfSignedIn(Context context, StudyDao dao) {
        if (!isFirebaseConfigured(context)) return;
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        backupToFirestore(context, dao, new SyncCallback() {
            @Override public void onSuccess(String message) {}
            @Override public void onError(String message) {}
        });
    }

    public static void backupToFirestore(Context context, StudyDao dao, SyncCallback callback) {
        if (!isFirebaseConfigured(context)) {
            callback.onError("google-services.json이 아직 추가되지 않았습니다.");
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onError("먼저 Google 로그인을 진행해 주세요.");
            return;
        }

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        Map<String, Object> payload = new HashMap<>();
        List<Map<String, Object>> ttList = new ArrayList<>();
        for (TimetableEntity t : dao.getAllTimetables()) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", t.id);
            m.put("date", (t.date != null && !t.date.isEmpty()) ? t.date : today);
            m.put("timeRange", t.timeRange);
            m.put("subjectCode", t.subjectCode);
            m.put("details", t.details);
            m.put("targetMinutes", t.targetMinutes);
            m.put("completed", t.completed);
            m.put("rewarded", t.rewarded);
            m.put("elapsedMs", t.elapsedMs);
            ttList.add(m);
        }
        payload.put("timetables", ttList);

        List<Map<String, Object>> taList = new ArrayList<>();
        for (TimeAttackEntity h : dao.getAllTimeAttacks()) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", h.id);
            m.put("title", h.title);
            m.put("targetMinutes", h.targetMinutes);
            m.put("actualMs", h.actualMs);
            m.put("status", h.status);
            m.put("completedAt", h.completedAt);
            taList.add(m);
        }
        payload.put("timeAttackHistory", taList);

        List<Map<String, Object>> subjList = new ArrayList<>();
        for (SubjectEntity s : dao.getAllSubjects()) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", s.id);
            m.put("name", s.name);
            m.put("color", s.colorHex);
            subjList.add(m);
        }
        payload.put("subjects", subjList);

        GameStateEntity game = dao.getGameState();
        if (game != null) {
            Map<String, Object> gm = new HashMap<>();
            gm.put("bonusExp", game.bonusExp);
            gm.put("claimedQuestsCsv", game.claimedQuestsCsv);
            gm.put("streakCount", game.streakCount);
            gm.put("lastStreakDate", game.lastStreakDate);
            gm.put("dailyDate", game.dailyDate);
            gm.put("dailyStudyMs", game.dailyStudyMs);
            gm.put("dailyTtCompletedCount", game.dailyTtCompletedCount);
            gm.put("dailyTaCount", game.dailyTaCount);
            payload.put("gameState", gm);
        }

        long now = System.currentTimeMillis();
        lastLocalPushTs = now;
        payload.put("updatedAt", now);

        FirebaseFirestore.getInstance().collection("users").document(user.getUid())
            .set(payload)
            .addOnSuccessListener(unused -> callback.onSuccess("Firestore 실시간 백업 완료"))
            .addOnFailureListener(e -> callback.onError("백업 실패: " + e.getMessage()));
    }

    public static void restoreFromFirestore(Context context, StudyDao dao, SyncCallback callback) {
        if (!isFirebaseConfigured(context)) {
            callback.onError("google-services.json이 아직 추가되지 않았습니다.");
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onError("먼저 Google 로그인을 진행해 주세요.");
            return;
        }

        FirebaseFirestore.getInstance().collection("users").document(user.getUid())
            .get()
            .addOnSuccessListener(doc -> {
                if (!doc.exists() || doc.getData() == null) {
                    callback.onError("클라우드 백업 데이터가 없습니다.");
                    return;
                }
                applySnapshotToRoom(dao, doc.getData());
                callback.onSuccess("Firestore 복원을 완료했습니다!");
            })
            .addOnFailureListener(e -> callback.onError("복원 실패: " + e.getMessage()));
    }

    public static void deleteAccountAndCloudData(Context context, SyncCallback callback) {
        if (!isFirebaseConfigured(context)) {
            callback.onError("Firebase 설정이 없습니다.");
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onError("로그인된 계정이 없습니다.");
            return;
        }
        String uid = user.getUid();
        stopRealtimeListener();
        FirebaseFirestore.getInstance().collection("users").document(uid).delete()
            .addOnCompleteListener(t -> user.delete()
                .addOnSuccessListener(unused -> callback.onSuccess("계정 탈퇴 및 클라우드 데이터 삭제가 완료되었습니다."))
                .addOnFailureListener(e -> callback.onError("재로그인이 필요할 수 있습니다: " + e.getMessage())));
    }

    @SuppressWarnings("unchecked")
    private static void applySnapshotToRoom(StudyDao dao, Map<String, Object> data) {
        if (data == null) return;
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        Object ttObj = data.get("timetables");
        if (ttObj instanceof List) {
            dao.clearTimetables();
            for (Object o : (List<Object>) ttObj) {
                if (!(o instanceof Map)) continue;
                Map<String, Object> m = (Map<String, Object>) o;
                TimetableEntity t = new TimetableEntity();
                t.id = m.get("id") != null ? String.valueOf(m.get("id")) : ("tt-" + System.currentTimeMillis());
                t.date = m.get("date") != null ? String.valueOf(m.get("date")) : today;
                t.timeRange = m.get("timeRange") != null ? String.valueOf(m.get("timeRange")) : "09:00 - 10:30";
                t.subjectCode = m.get("subjectCode") != null ? String.valueOf(m.get("subjectCode")) : "";
                t.details = m.get("details") != null ? String.valueOf(m.get("details")) : "";
                t.targetMinutes = m.get("targetMinutes") instanceof Number ? ((Number) m.get("targetMinutes")).intValue() : 60;
                t.completed = Boolean.TRUE.equals(m.get("completed"));
                t.rewarded = Boolean.TRUE.equals(m.get("rewarded"));
                t.elapsedMs = m.get("elapsedMs") instanceof Number ? ((Number) m.get("elapsedMs")).longValue() : 0L;
                dao.upsertTimetable(t);
            }
        }
        Object subjObj = data.get("subjects");
        if (subjObj instanceof List) {
            dao.clearSubjects();
            for (Object o : (List<Object>) subjObj) {
                if (!(o instanceof Map)) continue;
                Map<String, Object> m = (Map<String, Object>) o;
                SubjectEntity s = new SubjectEntity();
                s.id = m.get("id") != null ? String.valueOf(m.get("id")) : ("subj-" + System.currentTimeMillis());
                s.name = m.get("name") != null ? String.valueOf(m.get("name")) : "";
                s.colorHex = m.get("color") != null ? String.valueOf(m.get("color")) : "#6366F1";
                dao.upsertSubject(s);
            }
        }
        Object gameObj = data.get("gameState");
        if (gameObj instanceof Map) {
            Map<String, Object> gm = (Map<String, Object>) gameObj;
            GameStateEntity g = new GameStateEntity();
            g.bonusExp = gm.get("bonusExp") instanceof Number ? ((Number) gm.get("bonusExp")).longValue() : 0L;
            g.claimedQuestsCsv = gm.get("claimedQuestsCsv") != null ? String.valueOf(gm.get("claimedQuestsCsv")) : "";
            g.streakCount = gm.get("streakCount") instanceof Number ? ((Number) gm.get("streakCount")).intValue() : 0;
            g.lastStreakDate = gm.get("lastStreakDate") != null ? String.valueOf(gm.get("lastStreakDate")) : "";
            g.dailyDate = gm.get("dailyDate") != null ? String.valueOf(gm.get("dailyDate")) : "";
            g.dailyStudyMs = gm.get("dailyStudyMs") instanceof Number ? ((Number) gm.get("dailyStudyMs")).longValue() : 0L;
            g.dailyTtCompletedCount = gm.get("dailyTtCompletedCount") instanceof Number ? ((Number) gm.get("dailyTtCompletedCount")).intValue() : 0;
            g.dailyTaCount = gm.get("dailyTaCount") instanceof Number ? ((Number) gm.get("dailyTaCount")).intValue() : 0;
            dao.saveGameState(g);
        }
    }
}
