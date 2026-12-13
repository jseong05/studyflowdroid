package com.mlm.studymngr.data;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.mlm.studymngr.model.GameStateEntity;
import com.mlm.studymngr.model.SubjectEntity;
import com.mlm.studymngr.model.TimeAttackEntity;
import com.mlm.studymngr.model.TimetableEntity;

import java.util.List;

@Dao
public interface StudyDao {
    @Query("SELECT * FROM timetables")
    List<TimetableEntity> getAllTimetables();

    @Query("SELECT * FROM timetables WHERE id = :id LIMIT 1")
    TimetableEntity getTimetableById(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertTimetable(TimetableEntity item);

    @Update
    void updateTimetable(TimetableEntity item);

    @Delete
    void deleteTimetable(TimetableEntity item);

    @Query("DELETE FROM timetables")
    void clearTimetables();

    @Query("SELECT * FROM time_attacks ORDER BY id DESC")
    List<TimeAttackEntity> getAllTimeAttacks();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertTimeAttack(TimeAttackEntity record);

    @Delete
    void deleteTimeAttack(TimeAttackEntity record);

    @Query("DELETE FROM time_attacks")
    void clearTimeAttacks();

    @Query("SELECT * FROM subjects")
    List<SubjectEntity> getAllSubjects();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertSubject(SubjectEntity subject);

    @Query("DELETE FROM subjects")
    void clearSubjects();

    @Query("SELECT * FROM game_state WHERE id = 1 LIMIT 1")
    GameStateEntity getGameState();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveGameState(GameStateEntity state);
}
