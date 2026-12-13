package com.mlm.studymngr.data;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.model.SubjectEntity;
import com.mlm.studymngr.model.TimeAttackEntity;
import com.mlm.studymngr.model.TimetableEntity;

@Database(
    entities = {TimetableEntity.class, TimeAttackEntity.class, SubjectEntity.class, GameStateEntity.class},
    version = 1,
    exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase INSTANCE;

    public abstract StudyDao studyDao();

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                        context.getApplicationContext(),
                        AppDatabase.class,
                        "studymngr_room.db"
                    ).allowMainThreadQueries().build();
                }
            }
        }
        return INSTANCE;
    }
}
