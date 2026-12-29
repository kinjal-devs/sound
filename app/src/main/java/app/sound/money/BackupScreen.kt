package app.sound.money

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation

@Composable
fun BackupScreen(modifier: Modifier, onExport: (String) -> Unit, onImport: (String) -> Unit) {
    var passphrase by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("Backup & restore", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Keep a private copy of your finance records.", color = Color.Gray)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp), modifier = Modifier.padding(top = 18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Text("Encrypted local backup", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Text("AES-256-GCM encryption with a passphrase-derived key. The same passphrase can restore the file on another device.", color = Color.Gray)
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup passphrase (8+ characters)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = { onExport(passphrase) }, enabled = passphrase.length >= 8, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Export encrypted backup")
                }
                OutlinedButton(onClick = { onImport(passphrase) }, enabled = passphrase.length >= 8, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileUpload, null); Spacer(Modifier.width(8.dp)); Text("Choose backup to restore")
                }
            }
        }
        Text("Remember this passphrase. SOUND does not store or recover it. Losing it means the encrypted backup cannot be restored.", color = Color.Gray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 14.dp))
        Text("No cloud upload. You choose where the file is saved.", color = Color.Gray, modifier = Modifier.padding(top = 10.dp))
    }
}
