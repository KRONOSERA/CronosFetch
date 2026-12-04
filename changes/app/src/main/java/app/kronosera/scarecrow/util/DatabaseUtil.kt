// Modifications Copyright (c) 2026 KRONOSERA
// 2026-11-22: Move the source to the Scarecrow Kotlin namespace.

package app.kronosera.scarecrow.util

import androidx.room.Room
import app.kronosera.scarecrow.App.Companion.applicationScope
import app.kronosera.scarecrow.App.Companion.context
import app.kronosera.scarecrow.database.AppDatabase
import app.kronosera.scarecrow.database.backup.Backup
import app.kronosera.scarecrow.database.backup.BackupUtil.BackupType
import app.kronosera.scarecrow.database.backup.BackupUtil.decodeToBackup
import app.kronosera.scarecrow.database.objects.CommandTemplate
import app.kronosera.scarecrow.database.objects.CookieProfile
import app.kronosera.scarecrow.database.objects.DownloadedVideoInfo
import app.kronosera.scarecrow.database.objects.OptionShortcut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch


object DatabaseUtil {
    private const val DATABASE_NAME = "app_database"
    private val db = Room.databaseBuilder(
        context, AppDatabase::class.java, DATABASE_NAME
    ).build()
    private val dao = db.videoInfoDao()
    fun insertInfo(vararg infoList: DownloadedVideoInfo) {
        applicationScope.launch(Dispatchers.IO) {
            infoList.forEach { dao.insertInfoDistinctByPath(it) }
        }
    }

    fun forgetPath(path: String) = kotlinx.coroutines.runBlocking(Dispatchers.IO) { dao.deleteInfoByPath(path) }

    fun recordCompleted(info: DownloadedVideoInfo) = kotlinx.coroutines.runBlocking(Dispatchers.IO) { dao.insertInfoDistinctByPath(info) }

    init {
        applicationScope.launch {
            getTemplateFlow().collect {
                if (it.isEmpty()) PreferenceUtil.initializeTemplateSample()
            }
        }
    }

    fun getDownloadHistoryFlow() = dao.getDownloadHistoryFlow()

    private suspend fun getDownloadHistory() = dao.getDownloadHistory()

    fun getTemplateFlow() = dao.getTemplateFlow()

    fun getCookiesFlow() = dao.getCookieProfileFlow()

    fun getShortcuts() = dao.getOptionShortcuts()

    suspend fun deleteShortcut(shortcut: OptionShortcut) = dao.deleteShortcut(shortcut)
    suspend fun insertShortcut(shortcut: OptionShortcut) = dao.insertShortcut(shortcut)

    suspend fun getCookieById(id: Int) = dao.getCookieById(id)
    suspend fun deleteCookieProfile(profile: CookieProfile) = dao.deleteCookieProfile(profile)

    suspend fun insertCookieProfile(profile: CookieProfile) = dao.insertCookieProfile(profile)

    suspend fun updateCookieProfile(profile: CookieProfile) = dao.updateCookieProfile(profile)
    suspend fun getTemplateList() = dao.getTemplateList()
    suspend fun getShortcutList() = dao.getShortcutList()
    suspend fun deleteInfoList(
        infoList: List<DownloadedVideoInfo>,
    ) {
        dao.deleteInfoList(infoList)
    }

    suspend fun relinkHistory(id: Int, path: String) = dao.relinkHistory(id, path)

    suspend fun getInfoById(id: Int): DownloadedVideoInfo = dao.getInfoById(id)
    suspend fun deleteInfoById(id: Int) = dao.deleteInfoById(id)

    suspend fun insertTemplate(commandTemplate: CommandTemplate) =
        dao.insertTemplate(commandTemplate)

    suspend fun updateTemplate(commandTemplate: CommandTemplate) {
        dao.updateTemplate(commandTemplate)
    }

    suspend fun importBackup(backup: Backup, types: Set<BackupType>): Int {
        var cnt = 0
        backup.run {
            if (types.contains(BackupType.DownloadHistory)) {
                val paths = getDownloadHistory().mapTo(mutableSetOf()) { it.videoPath }
                downloadHistory.orEmpty().forEach { item ->
                    if (paths.add(item.videoPath)) {
                        dao.insertInfoDistinctByPath(item.copy(id = 0))
                        cnt++
                    }
                }
            }
            if (types.contains(BackupType.CommandTemplate)) {
                if (templates != null) {
                    val templateList = getTemplateList()
                    dao.importTemplates(
                        templates.filterNot {
                            templateList.contains(it)
                        }.map { it.copy(id = 0) }.also { cnt += it.size }
                    )
                }
            }
            if (types.contains(BackupType.CommandShortcut)) {
                val shortcutList = getShortcutList()
                if (shortcuts != null) {
                    dao.insertAllShortcuts(
                        shortcuts.filterNot {
                            shortcutList.contains(it)
                        }.map { it.copy(id = 0) }.also { cnt += it.size }
                    )
                }
            }
        }
        return cnt
    }

    suspend fun importTemplatesFromJson(json: String): Int {
        json.decodeToBackup().onSuccess { backup ->
            return importBackup(
                backup = backup,
                types = setOf(BackupType.CommandTemplate, BackupType.CommandShortcut)
            )
        }.onFailure { app.kronosera.scarecrow.util.SafeDiagnostics.report(it) }
        return 0
    }

    suspend fun deleteTemplateById(id: Int) = dao.deleteTemplateById(id)

    suspend fun deleteTemplates(templates: List<CommandTemplate>) = dao.deleteTemplates(templates)


    private const val TAG = "DatabaseUtil"
}