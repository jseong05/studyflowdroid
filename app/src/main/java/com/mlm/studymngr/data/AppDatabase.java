package com.mlm.studymngr.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.model.SubjectEntity;
import com.mlm.studymngr.model.TimeAttackEntity;
import com.mlm.studymngr.model.TimetableEntity;

@Database(
    entities = {TimetableEntity.class, TimeAttackEntity.class, SubjectEntity.class, GameStateEntity.class},
    version = 2,
    exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase INSTANCE;

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE timetables ADD COLUMN date TEXT NOT NULL DEFAULT ''");
        }
    };

    public abstract StudyDao studyDao();

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                        context.getApplicationContext(),
                        AppDatabase.class,
                        "studymngr_room.db"
                    )
                    .addMigrations(MIGRATION_1_2)
                    .allowMainThreadQueries()
                    .build();
                }
            }
        }
        return INSTANCE;
    }
}
