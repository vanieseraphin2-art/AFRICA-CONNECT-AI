package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GeneratedProjectPlan
import com.example.data.PlanGeneratorState
import com.example.data.ProjectCard
import com.example.data.ProjectStatus
import com.example.data.Sector
import com.example.data.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectorBadge
import com.example.ui.components.StatusPill

@Composable
fun ProjectsScreen(
    projectsState: UiState<List<ProjectCard>>,
    planGeneratorState: PlanGeneratorState,
    openGeneratorInitially: Boolean,
    onConsumedInitialGenerator: () -> Unit,
    onGeneratePlan: (String) -> Unit,
    onResetGenerator: () -> Unit,
    onCreateProject: (String, String, Sector, ProjectStatus, String, List<String>, () -> Unit) -> Unit,
    onUpdateProject: (String, String, String, Sector, ProjectStatus, String, List<String>, () -> Unit) -> Unit,
    onCycleStatus: (String, ProjectStatus) -> Unit,
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf<Sector?>(null) }

    var showEditor by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectCard?>(null) }
    var deletingProject by remember { mutableStateOf<ProjectCard?>(null) }
    var showAiDialog by remember { mutableStateOf(openGeneratorInitially) }

    if (openGeneratorInitially) {
        onConsumedInitialGenerator()
    }

    val allProjects = (projectsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allProjects, searchQuery, selectedFilter) {
        allProjects.filter { project ->
            val matchesSector = selectedFilter == null || project.category == selectedFilter?.apiValue
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                project.title.lowercase().contains(q) ||
                project.summary.lowercase().contains(q) ||
                project.targetAudience.lowercase().contains(q)
            matchesSector && matchesSearch
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Projets & Opportunités",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        onResetGenerator()
                        showAiDialog = true
                    },
                    modifier = Modifier.testTag("projects_ai_generator_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Idée → Plan")
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Rechercher un projet...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("projects_search_input")
            )

            // Category filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("Tous") },
                        modifier = Modifier.testTag("filter_sector_all")
                    )
                }
                items(Sector.entries) { sector ->
                    FilterChip(
                        selected = selectedFilter == sector,
                        onClick = {
                            selectedFilter = if (selectedFilter == sector) null else sector
                        },
                        label = { Text(sector.labelFr) },
                        modifier = Modifier.testTag("filter_sector_${sector.apiValue.lowercase()}")
                    )
                }
            }

            // List
            when (projectsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = projectsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            EmptyStatePanel(
                                title = if (allProjects.isEmpty())
                                    "Créez votre premier projet"
                                else
                                    "Aucun résultat",
                                description = if (allProjects.isEmpty())
                                    "Décrivez une idée à l'IA pour obtenir un plan structuré complet ou ajoutez une fiche manuellement."
                                else
                                    "Essayez un autre filtre ou mot-clé.",
                                action = if (allProjects.isEmpty()) {
                                    {
                                        Button(
                                            onClick = {
                                                onResetGenerator()
                                                showAiDialog = true
                                            },
                                            modifier = Modifier.testTag("projects_empty_ai_button")
                                        ) {
                                            Text("Générer avec l'IA")
                                        }
                                    }
                                } else null
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { project ->
                                ProjectCardItem(
                                    project = project,
                                    onShare = {
                                        val shareText = buildString {
                                            appendLine(project.title)
                                            appendLine()
                                            appendLine(project.summary)
                                            if (project.targetAudience.isNotBlank()) {
                                                appendLine()
                                                appendLine("Public cible : ${project.targetAudience}")
                                            }
                                            if (project.nextSteps.isNotEmpty()) {
                                                appendLine()
                                                appendLine("Prochaines étapes :")
                                                project.nextSteps.forEach { appendLine("• $it") }
                                            }
                                            appendLine()
                                            append("Créé avec Afro Connect AI")
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, project.title)
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Partager le projet"))
                                    },
                                    onEdit = {
                                        editingProject = project
                                        showEditor = true
                                    },
                                    onCycleStatus = {
                                        val current = ProjectStatus.fromApi(project.status)
                                        val next = when (current) {
                                            ProjectStatus.IDEA -> ProjectStatus.IN_PROGRESS
                                            ProjectStatus.IN_PROGRESS -> ProjectStatus.ACTIVE
                                            ProjectStatus.ACTIVE -> ProjectStatus.IDEA
                                        }
                                        onCycleStatus(project.id, next)
                                    },
                                    onDelete = { deletingProject = project }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingProject = null
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("projects_add_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_add_project)
            )
        }
    }

    if (showAiDialog) {
        AiProjectGeneratorDialog(
            state = planGeneratorState,
            onGenerate = onGeneratePlan,
            onSavePlan = { plan ->
                onCreateProject(
                    plan.title,
                    plan.summary,
                    plan.category,
                    ProjectStatus.IDEA,
                    plan.targetAudience,
                    plan.nextSteps
                ) {
                    onResetGenerator()
                    showAiDialog = false
                }
            },
            onDismiss = {
                onResetGenerator()
                showAiDialog = false
            }
        )
    }

    if (showEditor) {
        ProjectEditorDialog(
            initial = editingProject,
            onSave = { title, summary, category, status, audience, steps ->
                val target = editingProject
                if (target == null) {
                    onCreateProject(title, summary, category, status, audience, steps) {
                        showEditor = false
                    }
                } else {
                    onUpdateProject(target.id, title, summary, category, status, audience, steps) {
                        showEditor = false
                    }
                }
            },
            onDismiss = { showEditor = false }
        )
    }

    if (deletingProject != null) {
        val target = deletingProject!!
        AlertDialog(
            onDismissRequest = { deletingProject = null },
            title = { Text("Supprimer ce projet ?") },
            text = { Text("« ${target.title} » sera retiré définitivement de votre espace cloud.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProject(target.id)
                        deletingProject = null
                    },
                    modifier = Modifier.testTag("confirm_delete_project_button")
                ) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProject = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun ProjectCardItem(
    project: ProjectCard,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onCycleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_item_card_${project.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SectorBadge(Sector.fromApi(project.category))
                Surface(
                    onClick = onCycleStatus,
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    StatusPill(ProjectStatus.fromApi(project.status))
                }
            }

            Text(
                text = project.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = project.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (project.targetAudience.isNotBlank()) {
                Text(
                    text = "Cible : ${project.targetAudience}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (project.nextSteps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    project.nextSteps.take(4).forEach { step ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("share_project_${project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_project),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_project_${project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit_project),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_project_${project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_project),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiProjectGeneratorDialog(
    state: PlanGeneratorState,
    onGenerate: (String) -> Unit,
    onSavePlan: (GeneratedProjectPlan) -> Unit,
    onDismiss: () -> Unit
) {
    var ideaText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Générateur de plan IA") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = ideaText,
                    onValueChange = { if (it.length <= 400) ideaText = it },
                    label = { Text("Votre idée de projet") },
                    placeholder = { Text("Ex. : marketplace locale d'artisans africains avec paiement mobile") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = state !is PlanGeneratorState.Generating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_plan_idea_input")
                )

                when (state) {
                    is PlanGeneratorState.Generating -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Structuration de votre projet...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is PlanGeneratorState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    is PlanGeneratorState.Ready -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SectorBadge(state.plan.category)
                                Text(
                                    text = state.plan.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = state.plan.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (state.plan.targetAudience.isNotBlank()) {
                                    Text(
                                        text = "Cible : ${state.plan.targetAudience}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                state.plan.nextSteps.forEach { step ->
                                    Text("• $step", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    PlanGeneratorState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            if (state is PlanGeneratorState.Ready) {
                Button(
                    onClick = { onSavePlan(state.plan) },
                    modifier = Modifier.testTag("save_generated_plan_button")
                ) {
                    Text("Enregistrer")
                }
            } else {
                Button(
                    onClick = { onGenerate(ideaText) },
                    enabled = state !is PlanGeneratorState.Generating && ideaText.trim().length >= 5,
                    modifier = Modifier.testTag("run_plan_generator_button")
                ) {
                    Text("Générer")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

@Composable
private fun ProjectEditorDialog(
    initial: ProjectCard?,
    onSave: (String, String, Sector, ProjectStatus, String, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var summary by remember(initial) { mutableStateOf(initial?.summary.orEmpty()) }
    var targetAudience by remember(initial) { mutableStateOf(initial?.targetAudience.orEmpty()) }
    var stepsRaw by remember(initial) { mutableStateOf(initial?.nextSteps?.joinToString("\n").orEmpty()) }
    var category by remember(initial) { mutableStateOf(Sector.fromApi(initial?.category)) }
    var status by remember(initial) { mutableStateOf(ProjectStatus.fromApi(initial?.status)) }

    val canSave = title.trim().length >= 2 && summary.trim().length >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouveau projet" else "Modifier le projet") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text("Titre") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_title_input")
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { if (it.length <= 500) summary = it },
                    label = { Text("Résumé / Pitch") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_summary_input")
                )
                OutlinedTextField(
                    value = targetAudience,
                    onValueChange = { if (it.length <= 160) targetAudience = it },
                    label = { Text("Public cible (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Catégorie", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Sector.entries) { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item.labelFr) }
                        )
                    }
                }
                Text("Statut", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProjectStatus.entries) { item ->
                        FilterChip(
                            selected = status == item,
                            onClick = { status = item },
                            label = { Text(item.labelFr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = stepsRaw,
                    onValueChange = { stepsRaw = it },
                    label = { Text("Étapes (une par ligne, max 8)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val steps = stepsRaw.lines()
                        .map { it.trim().take(160) }
                        .filter { it.isNotEmpty() }
                        .take(8)
                    onSave(title, summary, category, status, targetAudience, steps)
                },
                enabled = canSave,
                modifier = Modifier.testTag("save_project_dialog_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
