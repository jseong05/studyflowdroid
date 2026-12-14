package com.mlm.studymngr.util;

import android.util.Xml;

import com.mlm.studymngr.data.StudyDao;
import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.model.SubjectEntity;
import com.mlm.studymngr.model.TimeAttackEntity;
import com.mlm.studymngr.model.TimetableEntity;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlSerializer;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class XmlBackupManager {

    public static void exportToStream(StudyDao dao, OutputStream out) throws Exception {
        List<TimetableEntity> timetables = dao.getAllTimetables();
        List<TimeAttackEntity> history = dao.getAllTimeAttacks();
        List<SubjectEntity> subjects = dao.getAllSubjects();
        GameStateEntity game = dao.getGameState();
        if (game == null) game = new GameStateEntity();
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());

        XmlSerializer xs = Xml.newSerializer();
        StringWriter writer = new StringWriter();
        xs.setOutput(writer);
        xs.startDocument("UTF-8", true);
        xs.startTag("", "StudyFlowBackup");
        xs.attribute("", "exportedAt", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(new Date()));

        xs.startTag("", "gamification");
        writeTag(xs, "bonusExp", String.valueOf(game.bonusExp));
        writeTag(xs, "claimedQuests", game.claimedQuestsCsv != null ? game.claimedQuestsCsv : "");
        writeTag(xs, "streakCount", String.valueOf(game.streakCount));
        writeTag(xs, "lastStreakDate", game.lastStreakDate != null ? game.lastStreakDate : "");
        writeTag(xs, "dailyDate", game.dailyDate != null ? game.dailyDate : "");
        writeTag(xs, "dailyStudyMs", String.valueOf(game.dailyStudyMs));
        writeTag(xs, "dailyTtCompletedCount", String.valueOf(game.dailyTtCompletedCount));
        writeTag(xs, "dailyTaCount", String.valueOf(game.dailyTaCount));
        xs.endTag("", "gamification");

        xs.startTag("", "subjects");
        for (SubjectEntity s : subjects) {
            xs.startTag("", "subject");
            xs.attribute("", "id", s.id);
            writeTag(xs, "name", s.name);
            writeTag(xs, "color", s.colorHex);
            xs.endTag("", "subject");
        }
        xs.endTag("", "subjects");

        xs.startTag("", "timetables");
        for (TimetableEntity t : timetables) {
            xs.startTag("", "item");
            xs.attribute("", "id", t.id);
            writeTag(xs, "date", (t.date != null && !t.date.isEmpty()) ? t.date : today);
            writeTag(xs, "timeRange", t.timeRange);
            writeTag(xs, "subjectCode", t.subjectCode);
            writeTag(xs, "details", t.details);
            writeTag(xs, "targetMinutes", String.valueOf(t.targetMinutes));
            writeTag(xs, "completed", String.valueOf(t.completed));
            writeTag(xs, "rewarded", String.valueOf(t.rewarded));
            writeTag(xs, "elapsedMs", String.valueOf(t.elapsedMs));
            xs.endTag("", "item");
        }
        xs.endTag("", "timetables");

        xs.startTag("", "timeAttackHistory");
        for (TimeAttackEntity h : history) {
            xs.startTag("", "record");
            xs.attribute("", "id", h.id);
            writeTag(xs, "title", h.title);
            writeTag(xs, "targetMinutes", String.valueOf(h.targetMinutes));
            writeTag(xs, "actualMs", String.valueOf(h.actualMs));
            writeTag(xs, "status", h.status);
            writeTag(xs, "completedAt", h.completedAt);
            xs.endTag("", "record");
        }
        xs.endTag("", "timeAttackHistory");

        xs.endTag("", "StudyFlowBackup");
        xs.endDocument();

        out.write(writer.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    public static int importFromStream(StudyDao dao, InputStream in) throws Exception {
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(in, "UTF-8");

        dao.clearTimetables();
        dao.clearTimeAttacks();
        dao.clearSubjects();

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        GameStateEntity game = new GameStateEntity();
        TimetableEntity curTt = null;
        TimeAttackEntity curTa = null;
        SubjectEntity curSubj = null;
        String currentTag = "";
        int importedCount = 0;

        int eventType = parser.getEventType();
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                currentTag = parser.getName();
                if ("item".equals(currentTag)) {
                    curTt = new TimetableEntity();
                    String id = parser.getAttributeValue(null, "id");
                    curTt.id = id != null ? id : ("tt-" + System.currentTimeMillis());
                    curTt.date = today;
                } else if ("record".equals(currentTag)) {
                    curTa = new TimeAttackEntity();
                    String id = parser.getAttributeValue(null, "id");
                    curTa.id = id != null ? id : ("ta-" + System.currentTimeMillis());
                } else if ("subject".equals(currentTag)) {
                    curSubj = new SubjectEntity();
                    String id = parser.getAttributeValue(null, "id");
                    curSubj.id = id != null ? id : ("subj-" + System.currentTimeMillis());
                }
            } else if (eventType == XmlPullParser.TEXT) {
                String text = parser.getText();
                if (curTt != null) {
                    if ("date".equals(currentTag)) curTt.date = text != null ? text.trim() : today;
                    else if ("timeRange".equals(currentTag)) curTt.timeRange = text;
                    else if ("subjectCode".equals(currentTag)) curTt.subjectCode = text;
                    else if ("details".equals(currentTag)) curTt.details = text;
                    else if ("targetMinutes".equals(currentTag)) curTt.targetMinutes = parseIntSafe(text, 60);
                    else if ("completed".equals(currentTag)) curTt.completed = "true".equals(text);
                    else if ("rewarded".equals(currentTag)) curTt.rewarded = "true".equals(text);
                    else if ("elapsedMs".equals(currentTag)) curTt.elapsedMs = parseLongSafe(text, 0);
                } else if (curTa != null) {
                    if ("title".equals(currentTag)) curTa.title = text;
                    else if ("targetMinutes".equals(currentTag)) curTa.targetMinutes = parseIntSafe(text, 20);
                    else if ("actualMs".equals(currentTag)) curTa.actualMs = parseLongSafe(text, 0);
                    else if ("status".equals(currentTag)) curTa.status = text;
                    else if ("completedAt".equals(currentTag)) curTa.completedAt = text;
                } else if (curSubj != null) {
                    if ("name".equals(currentTag)) curSubj.name = text;
                    else if ("color".equals(currentTag)) curSubj.colorHex = text;
                } else {
                    if ("bonusExp".equals(currentTag)) game.bonusExp = parseLongSafe(text, 0);
                    else if ("claimedQuests".equals(currentTag)) game.claimedQuestsCsv = text;
                    else if ("streakCount".equals(currentTag)) game.streakCount = parseIntSafe(text, 0);
                    else if ("lastStreakDate".equals(currentTag)) game.lastStreakDate = text;
                    else if ("dailyDate".equals(currentTag)) game.dailyDate = text;
                    else if ("dailyStudyMs".equals(currentTag)) game.dailyStudyMs = parseLongSafe(text, 0);
                    else if ("dailyTtCompletedCount".equals(currentTag)) game.dailyTtCompletedCount = parseIntSafe(text, 0);
                    else if ("dailyTaCount".equals(currentTag)) game.dailyTaCount = parseIntSafe(text, 0);
                }
            } else if (eventType == XmlPullParser.END_TAG) {
                String endTag = parser.getName();
                if ("item".equals(endTag) && curTt != null) {
                    dao.upsertTimetable(curTt);
                    importedCount++;
                    curTt = null;
                } else if ("record".equals(endTag) && curTa != null) {
                    dao.upsertTimeAttack(curTa);
                    curTa = null;
                } else if ("subject".equals(endTag) && curSubj != null) {
                    dao.upsertSubject(curSubj);
                    curSubj = null;
                }
                currentTag = "";
            }
            eventType = parser.next();
        }
        dao.saveGameState(game);
        return importedCount;
    }

    private static void writeTag(XmlSerializer xs, String name, String value) throws Exception {
        xs.startTag("", name);
        xs.text(value != null ? value : "");
        xs.endTag("", name);
    }

    private static int parseIntSafe(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fallback; }
    }

    private static long parseLongSafe(String s, long fallback) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return fallback; }
    }
}
