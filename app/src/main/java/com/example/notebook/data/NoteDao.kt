package com.example.notebook.data

import androidx.room.*

@Dao
interface NoteDao {

    @Query("SELECT * FROM notes ORDER BY id DESC")
    fun getAll(): List<Note>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun getById(id: Long): Note?

    @Insert
    fun insert(note: Note): Long

    @Update
    fun update(note: Note)

    @Delete
    fun delete(note: Note)
}
