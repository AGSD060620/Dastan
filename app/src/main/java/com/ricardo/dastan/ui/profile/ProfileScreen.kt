package com.ricardo.dastan.ui.profile
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ricardo.dastan.R
import com.ricardo.dastan.data.ReaderSettings
/** 我的：设置 + 备份/恢复（zip，可选含书籍原文件，SAF 自选本地/网盘）。 */
@Composable
fun ProfileScreen(settings: ReaderSettings, onSettings: (ReaderSettings) -> Unit,
                  backupIncludeFiles: Boolean, onBackupIncludeFiles: (Boolean) -> Unit,
                  onExportBackup: () -> Unit, onImportBackup: () -> Unit, bookCount: Int) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("我的", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Text("阅读设置", fontWeight = FontWeight.SemiBold)
        Text("字号 ${settings.fontSizeSp.toInt()} sp")
        Slider(settings.fontSizeSp, { onSettings(settings.copy(fontSizeSp = it)) }, valueRange = 14f..26f)
        Text("行距 ${"%.1f".format(settings.lineHeight)} 倍")
        Slider(settings.lineHeight, { onSettings(settings.copy(lineHeight = it)) }, valueRange = 1.3f..2.2f)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("纸色","护眼","夜间").forEach { t ->
                FilterChip(settings.theme == t, { onSettings(settings.copy(theme = t)) }, label = { Text(t) })
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 18.dp))
        Text("数据备份与恢复", fontWeight = FontWeight.SemiBold)
        Text("导出 zip 备份包（书架+书签+设置），保存位置自选，可选网盘。纯本地，无网络权限。",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("备份含书籍原文件", Modifier.weight(1f))
            Switch(backupIncludeFiles, onBackupIncludeFiles)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onExportBackup) { Text("导出备份") }
            OutlinedButton(onClick = onImportBackup) { Text("恢复备份") }
        }
        HorizontalDivider(Modifier.padding(vertical = 18.dp))
        Text("存储管理", fontWeight = FontWeight.SemiBold)
        Text("藏书 $bookCount 本 · 书籍文件存于应用私有目录", fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Text("关于达斯坦", fontWeight = FontWeight.SemiBold)
        Image(painterResource(R.drawable.dastan_logo), "达斯坦", Modifier.size(180.dp, 110.dp))
        Text("Dastan 0.2.0 · 本地电子书阅读器", fontSize = 13.sp)
    }
}
