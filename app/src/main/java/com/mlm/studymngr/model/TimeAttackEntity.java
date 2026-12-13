package com.mlm.studymngr.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "time_attacks")
public class TimeAttackEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    public String title = "";
    public int targetMinutes = 20;
    public long actualMs;
    public String status = "완료";
    public String completedAt = "";
}
