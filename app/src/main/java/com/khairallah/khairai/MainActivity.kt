package com.khairallah.khairai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Navy = Color(0xFF101827)
private val Panel = Color(0xFF1E293B)
private val Cyan = Color(0xFF48D7FF)
private val Muted = Color(0xFF9FB0C5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KhairApp(SecretVault(applicationContext), ChatStore(applicationContext)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhairApp(vault: SecretVault, store: ChatStore) {
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf(store.load()) }
    var draft by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf(vault.get().orEmpty()) }
    var model by remember { mutableStateOf("openrouter/auto") }
    var settings by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Navy, surface = Panel)) {
        Scaffold(
            containerColor = Navy,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("KHAIR AI", fontWeight = FontWeight.Bold)
                            Text(if (apiKey.isBlank()) "اضبط مفتاح API للبدء" else "مساعدك التقني السحابي",
                                color = Muted, fontSize = 11.sp)
                        }
                    },
                    actions = {
                        IconButton(onClick = { messages = emptyList(); store.save(messages) }) {
                            Icon(Icons.Default.DeleteOutline, "مسح المحادثة")
                        }
                        IconButton(onClick = { settings = true }) {
                            Icon(Icons.Default.Settings, "الإعدادات", tint = Cyan)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Navy)
                )
            },
            bottomBar = {
                Surface(color = Panel) {
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(enabled = !busy, onClick = {
                            val prompt = draft.trim()
                            if (prompt.isNotEmpty()) {
                                if (apiKey.isBlank()) settings = true else {
                                    draft = ""
                                    val history = messages + ChatMessage(prompt, true)
                                    messages = history
                                    store.save(history)
                                    busy = true
                                    error = null
                                    scope.launch {
                                        try {
                                            val answer = CloudChat.send(apiKey, model, history)
                                            messages = messages + ChatMessage(answer, false)
                                            store.save(messages)
                                        } catch (e: Exception) {
                                            error = e.message ?: "تعذر الاتصال."
                                        } finally { busy = false }
                                    }
                                }
                            }
                        }) { Icon(Icons.Default.Send, "إرسال", tint = Cyan) }
                        BasicTextField(
                            value = draft, onValueChange = { draft = it },
                            modifier = Modifier.weight(1f).background(Navy, RoundedCornerShape(14.dp)).padding(14.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                            decorationBox = { inner ->
                                if (draft.isEmpty()) Text("اكتب رسالتك هنا…", color = Muted)
                                inner()
                            }
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (messages.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.End) {
                        Text("مرحباً بك 👋", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text("أنا KHAIR AI، مساعدك في البرمجة والأمن السيبراني.", color = Muted)
                    }
                }
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { msg ->
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.fromUser) Arrangement.Start else Arrangement.End) {
                            Surface(
                                color = if (msg.fromUser) Color(0xFF16445A) else Panel,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(0.92f)
                            ) {
                                Text(msg.text, color = Color.White, modifier = Modifier.padding(13.dp),
                                    fontSize = 14.sp, lineHeight = 21.sp)
                            }
                        }
                    }
                    if (busy) item { Text("KHAIR AI يكتب الآن…", color = Cyan) }
                }
                error?.let { Text(it, color = Color(0xFFFF8A80), modifier = Modifier.padding(12.dp)) }
            }
        }

        if (settings) {
            AlertDialog(
                onDismissRequest = { settings = false },
                title = { Text("إعدادات الاتصال") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("مفتاح OpenRouter API")
                        OutlinedTextField(
                            value = apiKey, onValueChange = { apiKey = it },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true, placeholder = { Text("أدخل مفتاح API") }
                        )
                        Text("معرّف النموذج")
                        OutlinedTextField(value = model, onValueChange = { model = it }, singleLine = true)
                        Text("يُخزّن المفتاح مشفراً محلياً. لا تشاركه ولا ترفعه إلى GitHub.",
                            fontSize = 12.sp, color = Muted)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { vault.put(apiKey.trim()); settings = false }) { Text("حفظ") }
                },
                dismissButton = {
                    TextButton(onClick = { apiKey = ""; vault.clear(); settings = false }) { Text("مسح المفتاح") }
                }
            )
        }
    }
}
