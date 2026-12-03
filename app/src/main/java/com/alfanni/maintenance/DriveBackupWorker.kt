package com.alfanni.maintenance

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DriveBackupWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("drive_backup", Context.MODE_PRIVATE)
        val treeString = prefs.getString("tree_uri", null) ?: return Result.failure()
        val tree = DocumentFile.fromTreeUri(applicationContext, Uri.parse(treeString)) ?: return Result.retry()
        if (!tree.canWrite()) return Result.retry()

        val database = applicationContext.getDatabasePath("alfanni.db")
        if (!database.exists()) return Result.retry()

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val snapshot = File(applicationContext.cacheDir, "alfanni_backup_$stamp.db")
        return try {
            val db = SQLiteDatabase.openDatabase(database.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
            try {
                val safePath = snapshot.absolutePath.replace("'", "''")
                db.execSQL("VACUUM INTO '$safePath'")
            } finally { db.close() }

            val name = "AlFanni_AutoBackup_$stamp.db"
            val target = tree.createFile("application/octet-stream", name) ?: return Result.retry()
            applicationContext.contentResolver.openOutputStream(target.uri, "w")?.use { out ->
                snapshot.inputStream().use { input -> input.copyTo(out) }
            } ?: return Result.retry()
            snapshot.delete()
            Result.success()
        } catch (_: Exception) {
            snapshot.delete()
            Result.retry()
        }
    }
}
