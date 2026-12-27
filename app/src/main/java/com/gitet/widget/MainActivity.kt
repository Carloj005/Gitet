package com.gitet.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitet.widget.data.ApiResult
import com.gitet.widget.data.GitHubApiClient
import com.gitet.widget.data.PrefsStore
import com.gitet.widget.data.RepoSummary
import com.gitet.widget.widget.GitetWidgetProvider
import com.gitet.widget.work.SyncWorker
import kotlinx.coroutines.launch

private val GhBg = Color(0xFF0D1117)
private val GhSurface = Color(0xFF161B22)
private val GhBorder = Color(0xFF30363D)
private val GhTextPrimary = Color(0xFFE6EDF3)
private val GhTextSecondary = Color(0xFF8B949E)
private val GhBlue = Color(0xFF2F81F7)
private val GhGreen = Color(0xFF3FB950)
private val GhStar = Color(0xFFE3B341)
private val GhError = Color(0xFFF85149)

private val GitetColorScheme = darkColorScheme(
    primary = GhBlue,
    onPrimary = Color.White,
    background = GhBg,
    onBackground = GhTextPrimary,
    surface = GhSurface,
    onSurface = GhTextPrimary,
    outline = GhBorder
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        val isConfigureFlow = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
        if (isConfigureFlow) {
            setResult(RESULT_CANCELED)
        }

        val prefs = PrefsStore(this)

        setContent {
            MaterialTheme(colorScheme = GitetColorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = GhBg
                ) {
                    ConfigScreen(
                        prefs = prefs,
                        isConfigureFlow = isConfigureFlow,
                        onSaveComplete = {
                            if (isConfigureFlow) {
                                val resultValue = Intent().putExtra(
                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                    appWidgetId
                                )
                                setResult(RESULT_OK, resultValue)
                                finish()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfigScreen(
    prefs: PrefsStore,
    isConfigureFlow: Boolean,
    onSaveComplete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var token by remember { mutableStateOf(prefs.token) }
    var showToken by remember { mutableStateOf(false) }
    var availableRepos by remember { mutableStateOf(prefs.getAvailableRepos()) }
    var selectedRepos by remember { mutableStateOf(prefs.selectedRepos) }
    var refreshInterval by remember { mutableLongStateOf(prefs.refreshIntervalMinutes) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val filteredRepos = remember(availableRepos, searchQuery, selectedRepos) {
        val q = searchQuery.trim().lowercase()
        availableRepos
            .filter { q.isEmpty() || it.fullName.lowercase().contains(q) }
            .sortedWith(
                compareByDescending<RepoSummary> { it.fullName in selectedRepos }
                    .thenBy { it.fullName.lowercase() }
            )
    }

    val intervalOptions = listOf(15L to "15m", 30L to "30m", 60L to "1h", 180L to "3h")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Gitet",
                    color = GhTextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Monitora issues, PR e stelle sulla Home",
                    color = GhTextSecondary,
                    fontSize = 13.sp
                )
            }
            if (!isConfigureFlow) {
                IconButton(
                    onClick = {
                        val manager = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, GitetWidgetProvider::class.java)
                        if (manager.isRequestPinAppWidgetSupported) {
                            manager.requestPinAppWidget(provider, null, null)
                        } else {
                            Toast.makeText(
                                context,
                                "Tieni premuto sulla Home per aggiungere il widget.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.AddToHomeScreen,
                        contentDescription = "Aggiungi widget alla Home",
                        tint = GhBlue
                    )
                }
            }
        }

        // Main scrollable area
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Token card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GhSurface,
                    border = BorderStroke(1.dp, GhBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "GitHub Token (PAT)",
                                color = GhTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/settings/tokens/new?scopes=repo&description=Gitet")
                                    )
                                    runCatching { context.startActivity(intent) }.onFailure {
                                        Toast.makeText(
                                            context,
                                            "Nessun browser trovato per aprire GitHub.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Crea token", color = GhBlue, fontSize = 12.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        OutlinedTextField(
                            value = token,
                            onValueChange = { token = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("ghp_... o github_pat_...", color = GhTextSecondary) },
                            singleLine = true,
                            visualTransformation = if (showToken) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { showToken = !showToken }) {
                                    Icon(
                                        imageVector = if (showToken) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showToken) "Nascondi token" else "Mostra token",
                                        tint = GhTextSecondary
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GhBlue,
                                unfocusedBorderColor = GhBorder,
                                focusedTextColor = GhTextPrimary,
                                unfocusedTextColor = GhTextPrimary,
                                cursorColor = GhBlue
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                scope.launch {
                                    when (val res = GitHubApiClient.fetchUserRepositories(token.trim())) {
                                        is ApiResult.Success -> {
                                            prefs.token = token.trim()
                                            prefs.saveAvailableRepos(res.data)
                                            availableRepos = res.data
                                            val validNames = res.data.map { it.fullName }.toSet()
                                            selectedRepos = selectedRepos.intersect(validNames)
                                            if (res.data.isEmpty()) {
                                                errorMessage = "Nessuna repository trovata per questo token."
                                            }
                                        }
                                        is ApiResult.Error -> {
                                            errorMessage = res.message
                                        }
                                    }
                                    isLoading = false
                                }
                            },
                            enabled = !isLoading && token.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GhBorder)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = GhBlue
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Caricamento…", color = GhTextPrimary)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = GhBlue
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Carica repository", color = GhTextPrimary)
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = errorMessage!!,
                                color = GhError,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Refresh interval selector
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Frequenza aggiornamento",
                        color = GhTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        intervalOptions.forEach { (minutes, label) ->
                            FilterChip(
                                selected = refreshInterval == minutes,
                                onClick = { refreshInterval = minutes },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GhBlue.copy(alpha = 0.22f),
                                    selectedLabelColor = GhBlue,
                                    labelColor = GhTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = refreshInterval == minutes,
                                    borderColor = GhBorder,
                                    selectedBorderColor = GhBlue
                                )
                            )
                        }
                    }
                }
            }

            // Repo search + header
            if (availableRepos.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Repository (${selectedRepos.size} selezionate)",
                                color = GhTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (selectedRepos.isNotEmpty()) {
                                TextButton(
                                    onClick = { selectedRepos = emptySet() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Deseleziona", color = GhTextSecondary, fontSize = 12.sp)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Cerca repository…", color = GhTextSecondary) },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = GhTextSecondary
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Cancella ricerca",
                                            tint = GhTextSecondary
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GhBlue,
                                unfocusedBorderColor = GhBorder,
                                focusedTextColor = GhTextPrimary,
                                unfocusedTextColor = GhTextPrimary,
                                cursorColor = GhBlue
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                items(filteredRepos, key = { it.fullName }) { repo ->
                    val checked = repo.fullName in selectedRepos
                    RepoSelectionRow(
                        repo = repo,
                        checked = checked,
                        onToggle = {
                            selectedRepos = if (checked) {
                                selectedRepos - repo.fullName
                            } else {
                                selectedRepos + repo.fullName
                            }
                        }
                    )
                }
            } else {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Inserisci il token e premi \"Carica repository\"\nper scegliere quali mostrare nel widget.",
                            color = GhTextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        // Bottom Save button
        Surface(
            color = GhSurface,
            border = BorderStroke(1.dp, GhBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        isSaving = true
                        errorMessage = null
                        val trimmedToken = token.trim()
                        prefs.token = trimmedToken
                        prefs.selectedRepos = selectedRepos
                        prefs.refreshIntervalMinutes = refreshInterval

                        scope.launch {
                            if (trimmedToken.isNotBlank() && selectedRepos.isNotEmpty()) {
                                when (val res = GitHubApiClient.fetchRepoStats(trimmedToken, selectedRepos.toList())) {
                                    is ApiResult.Success -> {
                                        prefs.saveCachedStats(res.data)
                                        prefs.lastUpdatedMillis = System.currentTimeMillis()
                                        prefs.lastError = null
                                    }
                                    is ApiResult.Error -> {
                                        prefs.lastError = res.message
                                    }
                                }
                                SyncWorker.schedulePeriodic(context, refreshInterval)
                            } else {
                                prefs.saveCachedStats(emptyList())
                                SyncWorker.cancelPeriodic(context)
                            }

                            GitetWidgetProvider.updateAllWidgets(context)
                            isSaving = false
                            Toast.makeText(context, "Widget aggiornato!", Toast.LENGTH_SHORT).show()
                            onSaveComplete()
                        }
                    },
                    enabled = !isSaving && token.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GhGreen)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = GhBg
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Salvataggio…", color = GhBg, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = GhBg,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Salva e aggiorna widget (${selectedRepos.size})",
                            color = GhBg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoSelectionRow(
    repo: RepoSummary,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (checked) GhBlue.copy(alpha = 0.12f) else GhSurface,
        border = BorderStroke(1.dp, if (checked) GhBlue.copy(alpha = 0.6f) else GhBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = GhBlue,
                    uncheckedColor = GhTextSecondary,
                    checkmarkColor = Color.White
                )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = repo.name,
                        color = GhTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (repo.isPrivate) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Privata",
                            tint = GhTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(
                    text = repo.owner,
                    color = GhTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(GhStar.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = GhStar,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = repo.stars.toString(),
                    color = GhStar,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
