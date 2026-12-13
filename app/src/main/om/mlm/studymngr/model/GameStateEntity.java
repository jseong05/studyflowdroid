package com.mlm.studymngr.model;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "game_state")
public class GameStateEntity {
    @PrimaryKey
    public int id = 1;
    public long bonusExp;
    public String claimedQuestsCsv = "";
    public int streakCount;
    public String lastStreakDate = "";
    public String dailyDate = "";
    public long dailyStudyMs;
    public int dailyTtCompletedCount;
    public int dailyTaCount;
}
