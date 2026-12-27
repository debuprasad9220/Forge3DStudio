package com.forge3d.cad.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forge3d.cad.domain.model.DockTab
import com.forge3d.cad.ui.components.AddShapeSheet
import com.forge3d.cad.ui.components.BottomDock
import com.forge3d.cad.ui.components.CadTopBar
import com.forge3d.cad.ui.components.EditCsgSheet
import com.forge3d.cad.ui.components.ExtrudeBlueprintDialog
import com.forge3d.cad.ui.components.ImportExportSheet
import com.forge3d.cad.ui.components.SceneObjectsSheet
import com.forge3d.cad.ui.components.SettingsDialog
import com.forge3d.cad.ui.components.TransformSheet
import com.forge3d.cad.ui.components.ViewportContainer
import com.forge3d.cad.ui.state.CadViewModel
import com.forge3d.cad.ui.theme.ForgeColors

@Composable
fun CadEditorScreen(viewModel: CadViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrEmpty()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Android Storage Access Framework (SAF) Launchers — Offline-First, zero broad storage permissions
    val importStlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importStlFromUri(uri, queryFileName(context, uri))
    }
    val importObjLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importObjFromUri(uri, queryFileName(context, uri))
    }
    val importBlueprintLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.stageBlueprintFromUri(uri, queryFileName(context, uri))
    }
    val importJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importProjectJsonFromUri(uri)
    }
    val exportStlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("model/stl")) { uri ->
        if (uri != null) viewModel.exportStlToUri(uri)
    }
    val exportObjLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.exportObjToUri(uri)
    }
    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportJsonToUri(uri)
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(ForgeColors.AmoledBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = ForgeColors.AmoledBg,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = ForgeColors.SurfaceElevated,
                    contentColor = ForgeColors.TextPrimary
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CadTopBar(
                projectName = state.projectName,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                gridSnapEnabled = state.settings.gridSnapEnabled,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onToggleGridSnap = viewModel::toggleGridSnap,
                onOpenIo = { viewModel.selectTab(DockTab.IO) },
                onOpenSettings = { viewModel.setShowSettings(true) }
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ViewportContainer(
                    objects = state.objects,
                    selectedIds = state.selectedIds,
                    settings = state.settings,
                    printability = state.printability,
                    cameraPreset = state.latestCameraPreset,
                    cameraEventToken = state.cameraEventToken,
                    onPresetClick = viewModel::triggerCameraPreset,
                    onObjectTapped = { id ->
                        if (id != null) viewModel.selectObject(id) else viewModel.clearSelection()
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Collapsible Bottom Tool Sheet
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.activeTab != null,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    when (state.activeTab) {
                        DockTab.ADD -> AddShapeSheet(
                            state = state,
                            onSelectPrimitive = viewModel::selectPrimitive,
                            onUpdateParams = viewModel::updatePrimitiveParams,
                            onAddClick = viewModel::addSelectedPrimitive,
                            onClose = viewModel::closeSheet
                        )
                        DockTab.TRANSFORM -> TransformSheet(
                            state = state,
                            onModeChange = viewModel::setTransformMode,
                            onNudge = viewModel::nudgeSelected,
                            onDropToBed = viewModel::dropSelectedToBed,
                            onDuplicate = viewModel::duplicateSelected,
                            onDelete = viewModel::deleteSelected,
                            onRotateSnapChange = viewModel::setRotateSnap,
                            onUniformScaleChange = viewModel::setUniformScale,
                            onCsg = viewModel::applyCsg,
                            onClose = viewModel::closeSheet
                        )
                        DockTab.IO -> ImportExportSheet(
                            state = state,
                            onImportStl = { importStlLauncher.launch(arrayOf("*/*")) },
                            onImportObj = { importObjLauncher.launch(arrayOf("*/*")) },
                            onImportBlueprint = { importBlueprintLauncher.launch(arrayOf("*/*")) },
                            onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                            onExportStl = { exportStlLauncher.launch("${state.projectName}.stl") },
                            onExportObj = { exportObjLauncher.launch("${state.projectName}.obj") },
                            onExportJson = { exportJsonLauncher.launch("${state.projectName}.json") },
                            onShareStl = {
                                viewModel.shareStl { intent -> context.startActivity(intent) }
                            },
                            onClose = viewModel::closeSheet
                        )
                        DockTab.CSG -> EditCsgSheet(
                            state = state,
                            onCsg = viewModel::applyCsg,
                            onHollowWallChange = viewModel::setHollowWallMm,
                            onApplyHollow = viewModel::applyHollowShell,
                            onClose = viewModel::closeSheet
                        )
                        DockTab.OBJECTS -> SceneObjectsSheet(
                            state = state,
                            onSelect = viewModel::selectObject,
                            onToggleVisibility = viewModel::toggleVisibility,
                            onToggleLock = viewModel::toggleLock,
                            onDelete = viewModel::deleteObject,
                            onClose = viewModel::closeSheet
                        )
                        null -> Unit
                    }
                }
            }

            BottomDock(
                activeTab = state.activeTab,
                strings = state.strings,
                onTabSelected = viewModel::selectTab
            )
        }
    }

    if (state.showSettings) {
        SettingsDialog(
            state = state,
            onSetRenderMode = viewModel::setRenderMode,
            onSetLanguage = viewModel::setLanguage,
            onToggleGridSnap = viewModel::toggleGridSnap,
            onSetBedSize = viewModel::setBedSize,
            onSetProjectName = viewModel::setProjectName,
            onDismiss = { viewModel.setShowSettings(false) }
        )
    }

    val pendingBp = state.pendingBlueprint
    if (pendingBp != null) {
        ExtrudeBlueprintDialog(
            blueprint = pendingBp,
            title = state.strings.extrudeHeightTitle,
            confirmLabel = state.strings.extrudeConfirm,
            onHeightChange = viewModel::updatePendingExtrudeHeight,
            onConfirm = viewModel::confirmBlueprintExtrude,
            onDismiss = viewModel::cancelPendingBlueprint
        )
    }
}

private fun queryFileName(context: Context, uri: Uri): String {
    var name = "imported_model"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) {
            name = cursor.getString(idx) ?: name
        }
    }
    return name
}
