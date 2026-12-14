package com.hiyedev.kompa

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hiyedev.kompa.data.CalendarRepository
import com.hiyedev.kompa.data.ShoppingListStore
import com.hiyedev.kompa.parser.Command
import com.hiyedev.kompa.parser.CommandParser
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {

    private lateinit var store: ShoppingListStore
    private lateinit var calendar: CalendarRepository
    private lateinit var speaker: Speaker
    private val parser = CommandParser()

    private val heard = mutableStateOf("")
    private val reply = mutableStateOf("Pulsa «Hablar» y dime qué apunto.")
    private val items = mutableStateListOf<String>()
    private var pendingEvent: Command? = null

    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val text = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (result.resultCode == RESULT_OK && !text.isNullOrBlank()) handleText(text)
        }

    private val calendarPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val cmd = pendingEvent
            pendingEvent = null
            if (cmd != null && grants.values.all { it }) {
                createEvent(cmd)
            } else {
                respond("Sin permiso de calendario no puedo agendar.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = ShoppingListStore(this)
        calendar = CalendarRepository(this)
        speaker = Speaker(this)
        refreshList()

        setContent {
            KompaTheme {
                AssistantScreen(
                    heard = heard.value,
                    reply = reply.value,
                    items = items,
                    onListen = ::startListening,
                    onSend = ::handleText,
                    onRemove = { item ->
                        store.remove(item)
                        refreshList()
                    },
                    onClear = {
                        store.clear()
                        refreshList()
                    },
                )
            }
        }

        if (savedInstanceState == null) startListening()
    }

    /** Si se invoca como asistente estando ya abierta, vuelve a escuchar. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        startListening()
    }

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "¿Qué apunto?")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            respond("No encuentro el reconocimiento de voz de Google. Puedes escribir la orden abajo.")
        }
    }

    private fun handleText(text: String) {
        heard.value = text
        val cmd = parser.parse(text, LocalDateTime.now())
        when (cmd.type) {
            Command.Type.ADD_ITEMS -> {
                val added = store.addAll(cmd.items)
                refreshList()
                respond(
                    if (added.isEmpty()) "Ya estaba en la lista."
                    else "Apuntado: ${Replies.join(added)}."
                )
            }
            Command.Type.REMOVE_ITEMS -> {
                val removed = store.removeAll(cmd.items)
                refreshList()
                respond(
                    if (removed.isEmpty()) "No encuentro ${Replies.join(cmd.items)} en la lista."
                    else "Quitado: ${Replies.join(removed)}."
                )
            }
            Command.Type.READ_LIST -> {
                val all = store.getAll()
                respond(if (all.isEmpty()) "La lista está vacía." else "En la lista hay: ${Replies.join(all)}.")
            }
            Command.Type.CLEAR_LIST -> {
                store.clear()
                refreshList()
                respond("Lista vaciada.")
            }
            Command.Type.CREATE_EVENT -> {
                if (calendar.hasPermission()) {
                    createEvent(cmd)
                } else {
                    pendingEvent = cmd
                    calendarPermission.launch(calendar.permissions)
                }
            }
            Command.Type.MISSING_DATE ->
                respond("¿Para cuándo es «${cmd.title}»? Dímelo todo junto, por ejemplo: agenda ${cmd.title.lowercase()} el viernes a las 5.")
            else ->
                respond("No te he entendido. Prueba con «apunta leche en la lista» o «agenda dentista el jueves a las 6».")
        }
    }

    private fun createEvent(cmd: Command) {
        val id = try {
            calendar.insertEvent(cmd.title, cmd.date, cmd.time)
        } catch (e: SecurityException) {
            null
        }
        respond(
            if (id == null) "No he podido crear el evento. ¿Tienes alguna cuenta de calendario en el móvil?"
            else "Agendado: ${cmd.title}, ${Replies.whenText(cmd.date, cmd.time)}."
        )
    }

    private fun respond(text: String) {
        reply.value = text
        speaker.say(text)
    }

    private fun refreshList() {
        items.clear()
        items.addAll(store.getAll())
    }
}

@Composable
private fun KompaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun AssistantScreen(
    heard: String,
    reply: String,
    items: List<String>,
    onListen: () -> Unit,
    onSend: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Kompa", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    if (heard.isNotBlank()) {
                        Text("«$heard»", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(reply, style = MaterialTheme.typography.titleMedium)
                }
            }

            Button(onClick = onListen, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("🎤  Hablar", style = MaterialTheme.typography.titleLarge)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Lista de la compra (${items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (items.isNotEmpty()) TextButton(onClick = onClear) { Text("Vaciar") }
            }

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(items, key = { it }) { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                        IconButton(onClick = { onRemove(item) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Quitar $item")
                        }
                    }
                    HorizontalDivider()
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    placeholder = { Text("O escríbelo aquí") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        if (typed.isNotBlank()) {
                            onSend(typed)
                            typed = ""
                        }
                    },
                ) { Text("Enviar") }
            }
        }
    }
}
