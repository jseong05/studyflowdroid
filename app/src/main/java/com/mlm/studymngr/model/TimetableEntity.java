package com.mlm.studymngr.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "timetables")
public class TimetableEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    public String date = "";
    public String timeRange = "09:00 - 10:30";
    public String subjectCode = "";
    public String details = "";
    public int targetMinutes = 90;
    public boolean completed;
    public boolean rewarded;
    public long elapsedMs;
}
