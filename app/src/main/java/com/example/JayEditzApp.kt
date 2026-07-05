package com.example

import androidx.compose.animation.core.LinearEasing
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray

sealed class Route(val route: String) {
    object Dashboard : Route("dashboard")
    object Input : Route("input")
    object Processing : Route("processing")
    object Output : Route("output")
}

data class ProjectEdit(val id: String, val name: String, val date: String, val status: String)

class JayEditzViewModel : ViewModel() {
    private val _projects = MutableStateFlow<List<ProjectEdit>>(
        listOf(
            ProjectEdit("1", "Summer Vlog 2026", "Jul 04, 2026", "Completed"),
            ProjectEdit("2", "Gaming Montage - Apex", "Jul 03, 2026", "Failed"),
            ProjectEdit("3", "Cinematic Reel", "Jul 05, 2026", "Processing")
        )
    )
    val projects: StateFlow<List<ProjectEdit>> = _projects.asStateFlow()

    private val _clipsUploaded = MutableStateFlow(0)
    val clipsUploaded: StateFlow<Int> = _clipsUploaded.asStateFlow()

    private val _editingPrompt = MutableStateFlow("")
    val editingPrompt: StateFlow<String> = _editingPrompt.asStateFlow()

    private val _processingStep = MutableStateFlow(0)
    val processingStep: StateFlow<Int> = _processingStep.asStateFlow()

    private val _exportResolution = MutableStateFlow("1080p")
    val exportResolution: StateFlow<String> = _exportResolution.asStateFlow()

    private val _exportFormat = MutableStateFlow("MP4")
    val exportFormat: StateFlow<String> = _exportFormat.asStateFlow()
    
    private val _exportAspectRatio = MutableStateFlow("9:16")
    val exportAspectRatio: StateFlow<String> = _exportAspectRatio.asStateFlow()

    private val _exportFps = MutableStateFlow("30")
    val exportFps: StateFlow<String> = _exportFps.asStateFlow()

    private val _selectedPreset = MutableStateFlow("Cinematic")
    val selectedPreset: StateFlow<String> = _selectedPreset.asStateFlow()

    private val _autoTrimResult = MutableStateFlow("")
    val autoTrimResult: StateFlow<String> = _autoTrimResult.asStateFlow()

    private val _isTrimming = MutableStateFlow(false)
    val isTrimming: StateFlow<Boolean> = _isTrimming.asStateFlow()

    fun uploadClip() {
        _clipsUploaded.value += 1
    }

    fun addNewProject(name: String) {
        val newProject = ProjectEdit(
            id = (_projects.value.size + 1).toString(),
            name = name,
            date = "Jul 05, 2026", // Mock date
            status = "Processing"
        )
        _projects.value = listOf(newProject) + _projects.value
    }

    fun autoTrim() {
        viewModelScope.launch {
            _isTrimming.value = true
            try {
                val plan = autoTrimPlan()
                try {
                    val json = Json.parseToJsonElement(plan).jsonObject
                    val segments = json["segments"]?.jsonArray
                    if (segments != null) {
                        _autoTrimResult.value = "AI detected ${segments.size} silent/low-action segments and removed them."
                    } else {
                        _autoTrimResult.value = "AI auto-trim complete."
                    }
                } catch (e: Exception) {
                    _autoTrimResult.value = "AI auto-trim complete."
                }
            } catch (e: Exception) {
                _autoTrimResult.value = "Auto-trim failed."
            } finally {
                _isTrimming.value = false
            }
        }
    }

    fun updatePrompt(prompt: String) {
        _editingPrompt.value = prompt
    }

    fun updateExportResolution(resolution: String) {
        _exportResolution.value = resolution
    }

    fun updateExportFormat(format: String) {
        _exportFormat.value = format
    }

    fun updateExportAspectRatio(aspectRatio: String) {
        _exportAspectRatio.value = aspectRatio
    }

    fun updateExportFps(fps: String) {
        _exportFps.value = fps
    }

    fun updateSelectedPreset(preset: String) {
        _selectedPreset.value = preset
    }

    private val editingApi: VideoEditingApi = MockVideoEditingApi()

    private val _processingLogs = MutableStateFlow<List<String>>(emptyList())
    val processingLogs: StateFlow<List<String>> = _processingLogs.asStateFlow()

    suspend fun startProcessing(onComplete: () -> Unit) {
        _processingStep.value = 0
        _processingLogs.value = emptyList()
        val request = EditRequest("vid_uploaded", _editingPrompt.value)
        
        // 1: Smart Trimming
        _processingStep.value = 1
        val trimRes = editingApi.applySmartTrimming(request)
        _processingLogs.value = _processingLogs.value + "Trim API: ${trimRes.message}"
        
        // 2: Transitions & Effects
        _processingStep.value = 2
        val transRes = editingApi.applyTransitions(request)
        _processingLogs.value = _processingLogs.value + "Effects API: ${transRes.message}"

        // 3: Beat Syncing
        _processingStep.value = 3
        val syncRes = editingApi.applyBeatSyncing(request)
        _processingLogs.value = _processingLogs.value + "BeatSync API: ${syncRes.message}"

        // 4: Sound Design
        _processingStep.value = 4
        val soundRes = editingApi.applySoundDesign(request)
        _processingLogs.value = _processingLogs.value + "Audio API: ${soundRes.message}"

        // 5: Color Grading
        _processingStep.value = 5
        val colorRes = editingApi.applyColorGrading(request)
        _processingLogs.value = _processingLogs.value + "Color API: ${colorRes.message}"
        
        delay(800) // Small pause before navigating
        onComplete()
    }
}

@Composable
fun JayEditzApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val viewModel: JayEditzViewModel = viewModel()

    NavHost(navController = navController, startDestination = Route.Dashboard.route, modifier = modifier) {
        composable(Route.Dashboard.route) {
            DashboardScreen(navController, viewModel)
        }
        composable(Route.Input.route) {
            InputScreen(navController, viewModel)
        }
        composable(Route.Processing.route) {
            ProcessingScreen(navController, viewModel)
        }
        composable(Route.Output.route) {
            OutputScreen(navController, viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(navController: NavHostController, viewModel: JayEditzViewModel) {
    val projects by viewModel.projects.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "jayeditz.ai",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    ) 
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(Route.Input.route) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.Black
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Project")
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp)
        ) {
            Text(
                text = "Recent Projects",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 16.dp)
            )
            
            projects.forEach { project ->
                ProjectCardItem(project)
            }
        }
    }
}

@Composable
fun ProjectCardItem(project: ProjectEdit) {
    var progress by remember { mutableFloatStateOf(0f) }
    val stages = listOf("Initializing...", "Smart Trimming...", "Transitions & Effects...", "Syncing Beats...", "Applying Color...", "Rendering...")
    var currentStage by remember { mutableIntStateOf(0) }

    LaunchedEffect(project.id, project.status) {
        if (project.status == "Processing") {
            while (progress < 1f) {
                kotlinx.coroutines.delay(500)
                progress += 0.03f
                if (progress >= 1f) {
                    progress = 0f // loop it for mock purposes or let it stay 1f
                }
                currentStage = (progress * (stages.size - 0.01f)).toInt().coerceAtLeast(0).coerceAtMost(stages.size - 1)
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clickable { 
                if (project.status == "Completed") {
                    // Mock navigation
                }
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = project.date,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                val statusColor = when(project.status) {
                    "Completed" -> Color(0xFF4CAF50)
                    "Processing" -> MaterialTheme.colorScheme.secondary
                    "Failed" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusColor.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = project.status,
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            if (project.status == "Processing") {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stages[currentStage],
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputScreen(navController: NavHostController, viewModel: JayEditzViewModel) {
    val clips by viewModel.clipsUploaded.collectAsState()
    val prompt by viewModel.editingPrompt.collectAsState()
    
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var selectedFileName by remember { mutableStateOf("") }
    
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedFileName = uri.lastPathSegment ?: "video.mp4"
            isUploading = true
            uploadProgress = 0f
        }
    }
    
    LaunchedEffect(isUploading) {
        if (isUploading) {
            while (uploadProgress < 1f) {
                uploadProgress += 0.05f
                kotlinx.coroutines.delay(100)
            }
            isUploading = false
            viewModel.uploadClip()
            viewModel.addNewProject(selectedFileName)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        
        Text(
            text = "jayeditz.ai",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "Elite AI-Powered Video Editing Engine",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        // Upload Clips Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
                    Icon(Icons.Default.Movie, contentDescription = "Movie", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("📥 Upload Raw Clips", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                
                Button(
                    onClick = { launcher.launch("video/*") },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isUploading
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add clip")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Select Video Files")
                }
                
                if (isUploading) {
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { uploadProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Uploading: ${(uploadProgress * 100).toInt()}%",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (clips > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "$clips clip(s) ready for processing",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    val isTrimming by viewModel.isTrimming.collectAsState()
                    val trimResult by viewModel.autoTrimResult.collectAsState()
                    
                    Button(
                        onClick = { viewModel.autoTrim() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary, 
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isTrimming
                    ) {
                        if (isTrimming) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyzing with Gemini...")
                        } else {
                            Icon(Icons.Default.ContentCut, contentDescription = "Auto Trim")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("AI Auto-Trim (Gemini)")
                        }
                    }
                    
                    if (trimResult.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = trimResult,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Prompt Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = "Prompt", tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("✍️ Enter Editing Prompt", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { viewModel.updatePrompt(it) },
                    placeholder = { Text("Describe vibe, music genre, effects, and aspect ratio...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        // Preset Selector
        val selectedPreset by viewModel.selectedPreset.collectAsState()
        val presets = listOf("Cinematic", "Vlog", "Gaming", "Lofi", "Hype")
        
        Text(
            text = "Select Aesthetic Style",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp, start = 4.dp)
        )
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(presets.size) { index ->
                val preset = presets[index]
                val isSelected = preset == selectedPreset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface)
                        .border(1.dp, if (isSelected) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp))
                        .clickable { viewModel.updateSelectedPreset(preset) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = preset,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Button(
            onClick = { navController.navigate(Route.Processing.route) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(16.dp),
            enabled = clips > 0 && prompt.isNotBlank()
        ) {
            Text("GENERATE EDIT", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun ProcessingScreen(navController: NavHostController, viewModel: JayEditzViewModel) {
    val currentStep by viewModel.processingStep.collectAsState()
    
    LaunchedEffect(Unit) {
        viewModel.startProcessing {
            navController.navigate(Route.Output.route) {
                popUpTo(Route.Processing.route) { inclusive = true }
            }
        }
    }

    val steps = listOf(
        "Smart Trimming",
        "Transitions & Effects",
        "Beat Syncing",
        "Sound Design",
        "Color Grading"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Processing Video...",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        steps.forEachIndexed { index, title ->
            val isComplete = currentStep > index + 1
            val isActive = currentStep == index + 1

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                val iconColor = if (isComplete) MaterialTheme.colorScheme.primary else if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant
                
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
                
                Spacer(modifier = Modifier.width(16.dp))
                
                Text(
                    text = title,
                    color = if (isComplete || isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        val progress by animateFloatAsState(
            targetValue = currentStep / 5f,
            animationSpec = tween(durationMillis = 1000, easing = LinearEasing),
            label = "progress"
        )
        
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surface
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        val logs by viewModel.processingLogs.collectAsState()
        
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                logs.takeLast(3).forEach { log ->
                    Text(
                        text = "> $log",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OutputScreen(navController: NavHostController, viewModel: JayEditzViewModel) {
    val resolution by viewModel.exportResolution.collectAsState()
    val format by viewModel.exportFormat.collectAsState()
    val aspectRatio by viewModel.exportAspectRatio.collectAsState()
    val fps by viewModel.exportFps.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        
        Text(
            text = "jayeditz.ai",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(32.dp))

        var isPlaying by remember { mutableStateOf(false) }
        var currentFrame by remember { mutableFloatStateOf(0f) }
        val totalFrames = 150f
        
        var isRendered by remember { mutableStateOf(false) }
        var isRenderingPreview by remember { mutableStateOf(false) }
        var renderProgress by remember { mutableFloatStateOf(0f) }
        var trimRange by remember { mutableStateOf(0f..totalFrames) }

        // Simulation for rendering in-browser
        LaunchedEffect(isRenderingPreview) {
            if (isRenderingPreview) {
                renderProgress = 0f
                while (renderProgress < 1f) {
                    renderProgress += 0.02f
                    kotlinx.coroutines.delay(30)
                }
                isRenderingPreview = false
                isRendered = true
            }
        }

        // Simulation for playing video
        LaunchedEffect(isPlaying, trimRange) {
            if (isPlaying) {
                if (currentFrame < trimRange.start || currentFrame >= trimRange.endInclusive) {
                    currentFrame = trimRange.start
                }
            }
            while (isPlaying) {
                if (currentFrame < trimRange.endInclusive) {
                    currentFrame += 1f
                    kotlinx.coroutines.delay(30) // ~30 fps
                } else {
                    isPlaying = false
                    currentFrame = trimRange.start
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            // Mock Video Player
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(
                        when (aspectRatio) {
                            "16:9" -> 16f / 9f
                            "1:1" -> 1f
                            else -> 9f / 16f
                        }
                    ) // Dynamic based on selection
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .border(1.dp, MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .clickable { 
                        if (isRendered) {
                            isPlaying = !isPlaying 
                        } else if (!isRenderingPreview) {
                            isRenderingPreview = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isRenderingPreview) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            progress = { renderProgress },
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Rendering In-Browser: ${(renderProgress * 100).toInt()}%", color = Color.White)
                    }
                } else if (!isRendered) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = "Render Preview",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Tap to Render In-Browser Preview", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    if (!isPlaying) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play Video",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .size(64.dp)
                                .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(32.dp))
                                .padding(12.dp)
                        )
                    } else {
                        // Visual indicator for final preview
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Final Edited Sequence",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Frame ${currentFrame.toInt()} / ${totalFrames.toInt()}",
                                color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Frame-by-frame Scrubber
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    enabled = isRendered
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = if (isRendered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                
                Slider(
                    value = currentFrame,
                    onValueChange = { 
                        isPlaying = false
                        currentFrame = it 
                    },
                    valueRange = 0f..totalFrames,
                    enabled = isRendered,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledThumbColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledActiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
                
                Text(
                    text = String.format("%02d:%02d", (currentFrame / 30).toInt(), (totalFrames / 30).toInt()),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isRendered) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        
        Text(
            text = "Your edit is ready!",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Let me know if you want to tweak the transitions, change the music, or adjust the color grade.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        
        Spacer(modifier = Modifier.weight(1f))
        
        if (isRendered) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Trim Export Sequence",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                RangeSlider(
                    value = trimRange,
                    onValueChange = { 
                        trimRange = it 
                        if (!isPlaying) currentFrame = it.start
                    },
                    valueRange = 0f..totalFrames,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = String.format("%02d:%02d", (trimRange.start / 30).toInt(), (totalFrames / 30).toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format("%02d:%02d", (trimRange.endInclusive / 30).toInt(), (totalFrames / 30).toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    listOf("9:16", "16:9", "1:1").forEach { ratio ->
                        val isSelected = aspectRatio == ratio
                        Box(
                            modifier = Modifier
                                .clickable { viewModel.updateExportAspectRatio(ratio) }
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = ratio,
                                color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Frame Rate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    listOf("30", "60").forEach { rate ->
                        val isSelected = fps == rate
                        Box(
                            modifier = Modifier
                                .clickable { viewModel.updateExportFps(rate) }
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = rate,
                                color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Resolution", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    listOf("1080p", "4K").forEach { res ->
                        val isSelected = resolution == res
                        Box(
                            modifier = Modifier
                                .clickable { viewModel.updateExportResolution(res) }
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = res,
                                color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Format", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    listOf("MP4", "MOV").forEach { fmt ->
                        val isSelected = format == fmt
                        Box(
                            modifier = Modifier
                                .clickable { viewModel.updateExportFormat(fmt) }
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = fmt,
                                color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        var isExporting by remember { mutableStateOf(false) }
        var showSavedMessage by remember { mutableStateOf(false) }

        LaunchedEffect(isExporting) {
            if (isExporting) {
                kotlinx.coroutines.delay(2000)
                isExporting = false
                showSavedMessage = true
                kotlinx.coroutines.delay(3000)
                showSavedMessage = false
            }
        }
        
        if (showSavedMessage) {
            Text(
                text = "✅ Video saved to Gallery!",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
        
        Button(
            onClick = { isExporting = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(16.dp),
            enabled = !isExporting
        ) {
            if (isExporting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("EXPORTING...", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            } else {
                Icon(Icons.Default.Download, contentDescription = "Export")
                Spacer(modifier = Modifier.width(8.dp))
                Text("EXPORT VIDEO", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        TextButton(
            onClick = {
                navController.navigate(Route.Input.route) {
                    popUpTo(0)
                }
            }
        ) {
            Text("Create New Edit", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
