package app.sound.money

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

@Composable
fun BackupScreen(modifier: Modifier, onExport: () -> Unit, onImport: () -> Unit) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("Backup & restore", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Keep a private copy of your finance records.", color = Color.Gray)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp), modifier = Modifier.padding(top = 18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Text("Encrypted local backup", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Text("AES-GCM encryption with a key stored by Android Keystore. The backup includes wallets, transactions, budgets and savings goals.", color = Color.Gray)
                Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Export encrypted backup") }
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FileUpload, null); Spacer(Modifier.width(8.dp)); Text("Choose backup to restore") }
            }
        }
        Text("Important: the encryption key is installation-specific. Reinstalling SOUND or moving the file to another device may make this backup unreadable. Keep the original app installation and test a restore before relying on a backup.", color = Color.Gray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 14.dp))
        Text("No cloud upload. You choose where the file is saved.", color = Color.Gray, modifier = Modifier.padding(top = 10.dp))
    }
}
