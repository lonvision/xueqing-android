package com.example.xueqing.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Room 数据访问接口
 */
@Dao
interface AppDao {

    // ---- 班级 ----

    @Query("SELECT * FROM class_groups ORDER BY createdAt ASC")
    fun observeAllClasses(): Flow<List<ClassGroupEntity>>

    @Query("SELECT * FROM class_groups WHERE id = :id LIMIT 1")
    fun observeClassById(id: Long): Flow<ClassGroupEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClass(group: ClassGroupEntity): Long

    @Delete
    suspend fun deleteClass(group: ClassGroupEntity)

    // ---- 学生 ----

    @Query("SELECT * FROM students ORDER BY sortIndex ASC, name ASC")
    fun observeAllStudents(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE classGroupId = :classGroupId ORDER BY sortIndex ASC, name ASC")
    fun observeStudentsByClass(classGroupId: Long): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE id = :id LIMIT 1")
    fun observeStudentById(id: Long): Flow<StudentEntity?>

    @Query("SELECT * FROM students WHERE id = :id LIMIT 1")
    suspend fun getStudentById(id: Long): StudentEntity?

    @Query("SELECT * FROM students WHERE classGroupId = :classGroupId ORDER BY sortIndex ASC, name ASC")
    suspend fun getStudentsByClass(classGroupId: Long): List<StudentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(students: List<StudentEntity>)

    @Update
    suspend fun updateStudents(students: List<StudentEntity>)

    @Delete
    suspend fun deleteStudent(student: StudentEntity)

    // ---- 作业提交 ----

    @Query("SELECT * FROM submissions ORDER BY date DESC")
    fun observeAllSubmissions(): Flow<List<SubmissionEntity>>

    @Query("SELECT * FROM submissions WHERE studentId = :studentId ORDER BY date DESC")
    fun observeSubmissionsByStudent(studentId: Long): Flow<List<SubmissionEntity>>

    @Query("SELECT * FROM submissions WHERE id = :id LIMIT 1")
    fun observeSubmissionById(id: Long): Flow<SubmissionEntity?>

    @Query("SELECT * FROM submissions WHERE id = :id LIMIT 1")
    suspend fun getSubmissionById(id: Long): SubmissionEntity?

    @Query("SELECT * FROM submissions WHERE studentId = :studentId ORDER BY date ASC")
    suspend fun getSubmissionsByStudent(studentId: Long): List<SubmissionEntity>

    @Query("SELECT * FROM submissions WHERE studentId IN (SELECT id FROM students WHERE classGroupId = :classGroupId)")
    suspend fun getSubmissionsByClass(classGroupId: Long): List<SubmissionEntity>

    @Query("SELECT * FROM submissions WHERE statusRaw IN ('pending', 'analyzing')")
    suspend fun getInterruptedSubmissions(): List<SubmissionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubmission(submission: SubmissionEntity): Long

    @Update
    suspend fun updateSubmission(submission: SubmissionEntity)

    @Delete
    suspend fun deleteSubmission(submission: SubmissionEntity)

    // ---- 周报告 ----

    @Query("SELECT * FROM weekly_reports ORDER BY weekStart DESC")
    fun observeAllReports(): Flow<List<WeeklyReportEntity>>

    @Query("SELECT * FROM weekly_reports WHERE studentId = :studentId ORDER BY weekStart DESC")
    fun observeReportsByStudent(studentId: Long): Flow<List<WeeklyReportEntity>>

    @Query("SELECT * FROM weekly_reports WHERE id = :id LIMIT 1")
    fun observeReportById(id: Long): Flow<WeeklyReportEntity?>

    @Query("SELECT * FROM weekly_reports WHERE studentId = :studentId")
    suspend fun getReportsByStudent(studentId: Long): List<WeeklyReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: WeeklyReportEntity): Long

    @Update
    suspend fun updateReport(report: WeeklyReportEntity)

    @Delete
    suspend fun deleteReport(report: WeeklyReportEntity)
}
