// package com.area.mobile

// import android.os.Bundle
// import androidx.activity.ComponentActivity
// import androidx.activity.compose.setContent
// import androidx.activity.enableEdgeToEdge
// import androidx.compose.foundation.layout.fillMaxSize
// import androidx.compose.foundation.layout.padding
// import androidx.compose.material3.Scaffold
// import androidx.compose.material3.Text
// import androidx.compose.runtime.Composable
// import androidx.compose.ui.Modifier
// import androidx.compose.ui.tooling.preview.Preview
// import com.area.mobile.ui.theme.Area_mobileTheme

// class MainActivity : ComponentActivity() {
//     override fun onCreate(savedInstanceState: Bundle?) {
//         super.onCreate(savedInstanceState)
//         enableEdgeToEdge()
//         setContent {
//             Area_mobileTheme {
//                 Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
//                     Greeting(
//                         name = "Android",
//                         modifier = Modifier.padding(innerPadding)
//                     )
//                 }
//             }
//         }
//     }
// }

// @Composable
// fun Greeting(name: String, modifier: Modifier = Modifier) {
//     Text(
//         text = "Hello $name!",
//         modifier = modifier
//     )
// }

// @Preview(showBackground = true)
// @Composable
// fun GreetingPreview() {
//     Area_mobileTheme {
//         Greeting("Android")
//     }
// }

package com.area.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class WorkflowItem(
    val id: String,
    val name: String,
    val summary: String,
    val enabled: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AreaPocScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AreaPocScreen() {
    var lang by remember { mutableStateOf("fr") }
    var serverUrl by remember { mutableStateOf("http://192.168.1.42:8080") }
    var pingStatus by remember { mutableStateOf("idle") }
    var pingDetail by remember { mutableStateOf("") }

    var workflows by remember {
        mutableStateOf(
            listOf(
                WorkflowItem("1", "GitHub Issue -> Slack", "Action: new issue · REAction: message", true),
                WorkflowItem("2", "Webhook -> Condition -> Email", "Action: payload · REAction: email", false),
                WorkflowItem("3", "Cron -> Health Check", "Action: schedule · REAction: ping", true)
            )
        )
    }

    val scope = rememberCoroutineScope()
    val client = remember {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    val texts = mapOf(
        "fr" to mapOf(
            "title" to "AREA Mobile — PoC",
            "serverLabel" to "Adresse du serveur API",
            "pingBtn" to "Tester /ping",
            "idle" to "Statut : non testé",
            "loading" to "Connexion en cours...",
            "ok" to "Serveur connecté",
            "error" to "Serveur inaccessible",
            "workflows" to "Mes Workflows",
            "active" to "Actif",
            "inactive" to "Inactif",
            "switchLang" to "EN"
        ),
        "en" to mapOf(
            "title" to "AREA Mobile — PoC",
            "serverLabel" to "API Server URL",
            "pingBtn" to "Test /ping",
            "idle" to "Status: untested",
            "loading" to "Connecting...",
            "ok" to "Server connected",
            "error" to "Server unreachable",
            "workflows" to "My Workflows",
            "active" to "Enabled",
            "inactive" to "Disabled",
            "switchLang" to "FR"
        )
    )

    fun t(key: String): String = texts[lang]?.get(key) ?: key

    fun testConnection() {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        if (cleanUrl.isEmpty()) {
            pingStatus = "error"
            pingDetail = "URL vide"
            return
        }
        pingStatus = "loading"
        pingDetail = ""

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val request = Request.Builder().url("$cleanUrl/ping").get().build()
                    client.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty().take(60)
                        if (response.isSuccessful) {
                            Pair("ok", "HTTP ${response.code} $body")
                        } else {
                            Pair("error", "HTTP ${response.code}")
                        }
                    }
                } catch (e: Exception) {
                    Pair("error", "${e.javaClass.simpleName}: ${e.message ?: "erreur réseau"}")
                }
            }
            pingStatus = result.first
            pingDetail = result.second
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t("title")) },
                actions = {
                    FilledTonalButton(
                        onClick = { lang = if (lang == "fr") "en" else "fr" },
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .semantics { contentDescription = "Changer la langue en ${t("switchLang")}" }
                    ) {
                        Text(t("switchLang"))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text(t("serverLabel")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(onClick = { testConnection() }) {
                            Text(t("pingBtn"))
                        }
                        Column {
                            Text(
                                text = t(pingStatus),
                                fontWeight = FontWeight.SemiBold,
                                color = when (pingStatus) {
                                    "ok" -> MaterialTheme.colorScheme.primary
                                    "error" -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (pingDetail.isNotEmpty()) {
                                Text(pingDetail, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            Text(
                text = t("workflows"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(workflows, key = { it.id }) { wf ->
                    val stateLabel = if (wf.enabled) t("active") else t("inactive")
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(wf.name, fontWeight = FontWeight.Bold)
                                Text("$wf.summary · $stateLabel", style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(
                                checked = wf.enabled,
                                onCheckedChange = { checked ->
                                    workflows = workflows.map {
                                        if (it.id == wf.id) it.copy(enabled = checked) else it
                                    }
                                },
                                modifier = Modifier.semantics {
                                    contentDescription = "${wf.name} ($stateLabel)"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
