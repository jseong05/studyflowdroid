package com.mlm.studymngr.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "subjects")
public class SubjectEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    public String name = "";
    public String colorHex = "#6366F1";
}
