package com.ricardo.dastan.data
import android.content.Context
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
/** 备份 zip：backup.json + books/原文件 + covers/封面。走 SAF 自选本地/网盘位置，纯本地无网络。 */
object BackupManager {
    fun exportZip(context: Context, repo: JsonBookRepository, includeFiles: Boolean): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(repo.exportBackupJson().toByteArray()); zip.closeEntry()
            if (includeFiles) {
                listOf("books", "covers", "avatar").forEach { sub ->
                    File(context.filesDir, sub).listFiles()?.filter { it.isFile }?.forEach { f ->
                        zip.putNextEntry(ZipEntry("$sub/${f.name}"))
                        f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                    }
                }
            }
        }
        return out.toByteArray()
    }
    fun importBackup(context: Context, repo: JsonBookRepository, bytes: ByteArray): Boolean {
        val isZip = bytes.size > 4 && bytes[0]==0x50.toByte() && bytes[1]==0x4B.toByte()
        if (!isZip) return repo.importBackupJson(BookParser.decodeText(bytes))
        return runCatching {
            var json: String? = null
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    val name = e.name.replace('\\','/')
                    when {
                        name == "backup.json" -> json = BookParser.decodeText(zip.readBytes())
                        name.startsWith("books/") || name.startsWith("covers/") || name.startsWith("avatar/") -> {
                            val safe = File(name).name // 防路径穿越，只取文件名
                            val dir = File(context.filesDir, name.substringBefore('/')).apply { mkdirs() }
                            File(dir, safe).outputStream().use { zip.copyTo(it) }
                        }
                        else -> zip.readBytes()
                    }
                    zip.closeEntry(); e = zip.nextEntry
                }
            }
            json?.let { repo.importBackupJson(it) } == true
        }.getOrDefault(false)
    }
}
