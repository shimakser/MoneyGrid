package by.shimakser.moneygrid.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import by.shimakser.moneygrid.data.local.DatabaseSeeder
import by.shimakser.moneygrid.data.local.MoneyGridDatabase
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import kotlinx.coroutines.flow.first
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object DataTools {

    private val stampFormat = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")

    fun backupDir(context: Context): File =
        File(context.filesDir, "backups").apply { mkdirs() }

    fun listBackups(context: Context): List<File> =
        backupDir(context).listFiles { file -> file.extension == "db" }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    fun createBackup(context: Context, daily: Boolean): File {
        checkpoint()
        val stamp = stampFormat.format(LocalDateTime.now())
        val file = File(backupDir(context), "${if (daily) "daily" else "manual"}-$stamp.db")
        copyDatabase(context, file)
        prune(context)
        return file
    }

    fun ensureDailyBackup(context: Context) {
        val today = LocalDate.now().toString()
        val exists = listBackups(context).any { it.name.startsWith("daily-$today") || it.name.startsWith("daily-${today.replace("-", "")}") }
        val already = listBackups(context).any { file ->
            file.name.startsWith("daily-") && file.name.contains(LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE))
        }
        if (exists || already) return
        runCatching { createBackup(context, daily = true) }
    }

    fun exportDatabase(context: Context, uri: Uri) {
        checkpoint()
        context.contentResolver.openOutputStream(uri)?.use { output ->
            databaseFile(context).inputStream().use { it.copyTo(output) }
        }
    }

    fun importDatabase(context: Context, uri: Uri) {
        val target = databaseFile(context)
        val temp = File(context.cacheDir, "import-moneygrid.db")
        context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { input.copyTo(it) }
        } ?: return
        if (temp.length() < 64) {
            temp.delete()
            return
        }
        ServiceLocator.database.close()
        temp.copyTo(target, overwrite = true)
        File(target.path + "-wal").delete()
        File(target.path + "-shm").delete()
        temp.delete()
        restart(context)
    }

    fun restoreBackup(context: Context, file: File) {
        ServiceLocator.database.close()
        file.copyTo(databaseFile(context), overwrite = true)
        File(databaseFile(context).path + "-wal").delete()
        File(databaseFile(context).path + "-shm").delete()
        restart(context)
    }

    suspend fun exportCsv(context: Context, uri: Uri) {
        val repository = ServiceLocator.repository
        val transactions = repository.observeTransactions().first()
        val accounts = repository.observeAccounts().first().associateBy { it.id }
        val categories = repository.observeCategories().first().associateBy { it.id }
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.appendLine("DATE,TYPE,FROM ACCOUNT,TO ACCOUNT,CATEGORY,AMOUNT,CURRENCY,AMOUNT 2,CURRENCY 2,NOTES")
            transactions.sortedBy { it.dateEpochDay }.forEach { tx ->
                val date = java.time.LocalDate.ofEpochDay(tx.dateEpochDay)
                val category = categories[tx.categoryId]
                val parent = category?.parentId?.let { categories[it] }
                val categoryName = when {
                    category == null -> ""
                    parent != null -> "${parent.name} (${category.name})"
                    else -> category.name
                }
                val to = when (tx.type) {
                    TransactionType.TRANSFER -> accounts[tx.toAccountId]?.name.orEmpty()
                    else -> categoryName
                }
                writer.appendLine(
                    listOf(
                        date.toString(),
                        tx.type.name,
                        accounts[tx.accountId]?.name.orEmpty(),
                        to,
                        categoryName,
                        tx.amountMinor.toMajor(),
                        tx.currency,
                        tx.amount2Minor?.toMajor().orEmpty(),
                        tx.currency2.orEmpty(),
                        csv(tx.note.orEmpty()),
                    ).joinToString(","),
                )
            }
        }
    }

    suspend fun deleteAll() {
        val db = ServiceLocator.database
        db.clearAllTables()
        DatabaseSeeder.seedDefaults(db)
    }

    private fun checkpoint() {
        runCatching {
            ServiceLocator.database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
        }
    }

    private fun copyDatabase(context: Context, target: File) {
        databaseFile(context).copyTo(target, overwrite = true)
    }

    private fun databaseFile(context: Context): File =
        context.getDatabasePath(MoneyGridDatabase.NAME)

    private fun prune(context: Context) {
        listBackups(context).drop(20).forEach { it.delete() }
    }

    private fun restart(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }

    private fun csv(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) "\"${value.replace("\"", "\"\"")}\"" else value

    private fun Long.toMajor(): String {
        val sign = if (this < 0) "-" else ""
        val abs = kotlin.math.abs(this)
        return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }
}
