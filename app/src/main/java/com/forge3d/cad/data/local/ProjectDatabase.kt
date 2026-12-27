package com.forge3d.cad.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.forge3d.cad.domain.io.ProjectJsonSerializer
import com.forge3d.cad.domain.io.SerializedProject
import com.forge3d.cad.domain.model.CadSettings
import com.forge3d.cad.domain.model.SceneObject

/**
 * Offline-first local SQLite auto-save database.
 * Uses Android's built-in SQLiteOpenHelper for zero KSP/annotation-processor overhead
 * and rock-solid API 26–37 compatibility.
 */
class ProjectDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_PROJECTS (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PROJECTS")
        onCreate(db)
    }

    fun saveWorkspace(projectName: String, settings: CadSettings, objects: List<SceneObject>) {
        val json = ProjectJsonSerializer.toJson(projectName, settings, objects)
        val values = ContentValues().apply {
            put("id", ACTIVE_WORKSPACE_ID)
            put("name", projectName)
            put("payload_json", json)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            TABLE_PROJECTS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun loadWorkspace(): SerializedProject? {
        return runCatching {
            readableDatabase.rawQuery(
                "SELECT payload_json FROM $TABLE_PROJECTS WHERE id = ? LIMIT 1",
                arrayOf(ACTIVE_WORKSPACE_ID)
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    ProjectJsonSerializer.fromJson(cursor.getString(0))
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    companion object {
        private const val DB_NAME = "forge3d_workspace.db"
        private const val DB_VERSION = 1
        private const val TABLE_PROJECTS = "projects"
        private const val ACTIVE_WORKSPACE_ID = "active_workspace"
    }
}
