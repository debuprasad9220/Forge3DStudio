package com.forge3d.cad.ui.state

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.forge3d.cad.core.localization.AppLanguage
import com.forge3d.cad.core.localization.AppStrings
import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.data.local.ProjectDatabase
import com.forge3d.cad.domain.geometry.CsgMode
import com.forge3d.cad.domain.geometry.CsgOperations
import com.forge3d.cad.domain.geometry.MeshAnalyzer
import com.forge3d.cad.domain.geometry.PrimitiveGenerator
import com.forge3d.cad.domain.io.BinaryStlExporter
import com.forge3d.cad.domain.io.DxfSvgExtruder
import com.forge3d.cad.domain.io.ObjExporter
import com.forge3d.cad.domain.io.ObjImporter
import com.forge3d.cad.domain.io.ProjectJsonSerializer
import com.forge3d.cad.domain.io.StlImporter
import com.forge3d.cad.domain.model.CadSettings
import com.forge3d.cad.domain.model.CameraPreset
import com.forge3d.cad.domain.model.DockTab
import com.forge3d.cad.domain.model.PrimitiveParams
import com.forge3d.cad.domain.model.PrimitiveType
import com.forge3d.cad.domain.model.PrintabilityReport
import com.forge3d.cad.domain.model.RenderMode
import com.forge3d.cad.domain.model.SceneObject
import com.forge3d.cad.domain.model.TransformMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.round

data class PendingBlueprint(
    val fileName: String,
    val content: String,
    val extrudeHeightMm: Float = 8f
)

data class CadUiState(
    val projectName: String = "Drone_Frame_v1",
    val objects: List<SceneObject> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val settings: CadSettings = CadSettings(),
    val activeTab: DockTab? = null,
    val showSettings: Boolean = false,
    val transformMode: TransformMode = TransformMode.MOVE,
    val uniformScale: Boolean = true,
    val selectedPrimitive: PrimitiveType = PrimitiveType.CUBE,
    val primitiveParams: PrimitiveParams = PrimitiveParams(),
    val hollowWallMm: Float = 2.0f,
    val pendingBlueprint: PendingBlueprint? = null,
    val printability: PrintabilityReport = PrintabilityReport(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val statusMessage: String? = null,
    val cameraEventToken: Long = 0L,
    val latestCameraPreset: CameraPreset = CameraPreset.RESET
) {
    val strings: AppStrings get() = AppStrings.forLanguage(settings.language)
    val primarySelected: SceneObject?
        get() = objects.firstOrNull { selectedIds.contains(it.id) }
}

class CadViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ProjectDatabase(application)
    private val undoStack = ArrayDeque<List<SceneObject>>()
    private val redoStack = ArrayDeque<List<SceneObject>>()

    private val _uiState = MutableStateFlow(CadUiState())
    val uiState: StateFlow<CadUiState> = _uiState.asStateFlow()

    private val palette = listOf(
        0xA5ABB5, 0x8E95A2, 0xB8BEC8, 0xC94A4A, 0x4E8FD9, 0x52B788, 0xD9A05B
    )
    private var colorCursor = 0

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = database.loadWorkspace()
            if (saved != null && saved.objects.isNotEmpty()) {
                val report = MeshAnalyzer.analyzePrintability(saved.objects, saved.settings)
                _uiState.update {
                    it.copy(
                        projectName = saved.projectName,
                        settings = saved.settings,
                        objects = saved.objects,
                        selectedIds = setOf(saved.objects.first().id),
                        printability = report
                    )
                }
            } else {
                // Seed initial showcase quadcopter frame so the viewport looks alive immediately
                val droneMesh = PrimitiveGenerator.createDroneFrameSample()
                val starter = SceneObject(
                    name = "Drone_Base_Frame",
                    typeLabel = "Sample CAD",
                    mesh = droneMesh,
                    colorRgb = 0xA8B0BA
                )
                val initial = listOf(starter)
                val report = MeshAnalyzer.analyzePrintability(initial, CadSettings())
                _uiState.update {
                    it.copy(
                        objects = initial,
                        selectedIds = setOf(starter.id),
                        printability = report
                    )
                }
                database.saveWorkspace(_uiState.value.projectName, _uiState.value.settings, initial)
            }
        }
    }

    fun selectTab(tab: DockTab?) {
        _uiState.update { state ->
            state.copy(activeTab = if (state.activeTab == tab) null else tab)
        }
    }

    fun closeSheet() {
        _uiState.update { it.copy(activeTab = null) }
    }

    fun setShowSettings(show: Boolean) {
        _uiState.update { it.copy(showSettings = show) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setProjectName(name: String) {
        val cleaned = name.trim().ifEmpty { "Untitled_Build" }
        _uiState.update { it.copy(projectName = cleaned) }
        persistAsync()
    }

    fun triggerCameraPreset(preset: CameraPreset) {
        _uiState.update {
            it.copy(
                latestCameraPreset = preset,
                cameraEventToken = it.cameraEventToken + 1L
            )
        }
    }

    fun selectPrimitive(type: PrimitiveType) {
        _uiState.update { it.copy(selectedPrimitive = type) }
    }

    fun updatePrimitiveParams(params: PrimitiveParams) {
        _uiState.update { it.copy(primitiveParams = params) }
    }

    fun addSelectedPrimitive() {
        val state = _uiState.value
        val mesh = PrimitiveGenerator.generate(state.selectedPrimitive, state.primitiveParams)
        val count = state.objects.count { it.typeLabel == state.selectedPrimitive.displayName } + 1
        val newObj = SceneObject(
            name = "${state.selectedPrimitive.displayName}_$count",
            typeLabel = state.selectedPrimitive.displayName,
            mesh = mesh,
            colorRgb = nextColor()
        )
        mutateObjects(
            newObjects = state.objects + newObj,
            newSelected = setOf(newObj.id),
            toast = "${newObj.name} added to plate"
        )
    }

    fun selectObject(id: String, multiSelect: Boolean = false) {
        _uiState.update { state ->
            val updated = if (multiSelect) {
                if (state.selectedIds.contains(id)) state.selectedIds - id else state.selectedIds + id
            } else {
                setOf(id)
            }
            state.copy(selectedIds = updated)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun toggleVisibility(id: String) {
        val state = _uiState.value
        val updated = state.objects.map {
            if (it.id == id) it.copy(isVisible = !it.isVisible) else it
        }
        mutateObjects(updated, state.selectedIds, recordUndo = false)
    }

    fun toggleLock(id: String) {
        val state = _uiState.value
        val updated = state.objects.map {
            if (it.id == id) it.copy(isLocked = !it.isLocked) else it
        }
        mutateObjects(updated, state.selectedIds, recordUndo = false)
    }

    fun duplicateSelected() {
        val state = _uiState.value
        val src = state.primarySelected ?: return
        val copy = src.copy(
            id = java.util.UUID.randomUUID().toString(),
            name = "${src.name}_copy",
            position = src.position + Vec3(15f, 15f, 0f),
            isLocked = false
        )
        mutateObjects(state.objects + copy, setOf(copy.id), toast = "Duplicated ${src.name}")
    }

    fun deleteObject(id: String) {
        val state = _uiState.value
        val remaining = state.objects.filterNot { it.id == id }
        val newSel = state.selectedIds - id
        mutateObjects(
            remaining,
            if (newSel.isEmpty()) remaining.firstOrNull()?.let { setOf(it.id) } ?: emptySet() else newSel,
            toast = "Object deleted"
        )
    }

    fun deleteSelected() {
        val id = _uiState.value.primarySelected?.id ?: return
        deleteObject(id)
    }

    fun setTransformMode(mode: TransformMode) {
        _uiState.update { it.copy(transformMode = mode) }
    }

    fun setUniformScale(enabled: Boolean) {
        _uiState.update { it.copy(uniformScale = enabled) }
    }

    fun nudgeSelected(axis: Char, delta: Float) {
        val state = _uiState.value
        val target = state.primarySelected ?: return
        if (target.isLocked) return

        val snap = state.settings.gridSnapEnabled
        val updated = when (state.transformMode) {
            TransformMode.MOVE -> {
                val step = if (snap) state.settings.gridSnapMm else 1f
                val d = delta * step
                val p = target.position
                val np = when (axis) {
                    'X' -> p.copy(x = snapVal(p.x + d, if (snap) step else 0f))
                    'Y' -> p.copy(y = snapVal(p.y + d, if (snap) step else 0f))
                    else -> p.copy(z = snapVal(p.z + d, if (snap) step else 0f))
                }
                target.copy(position = np)
            }
            TransformMode.ROTATE -> {
                val d = delta * state.settings.rotateSnapDeg
                val r = target.rotationDeg
                val nr = when (axis) {
                    'X' -> r.copy(x = (r.x + d) % 360f)
                    'Y' -> r.copy(y = (r.y + d) % 360f)
                    else -> r.copy(z = (r.z + d) % 360f)
                }
                target.copy(rotationDeg = nr)
            }
            TransformMode.SCALE -> {
                val factor = if (delta > 0) 1.1f else 0.9f
                val s = target.scale
                val ns = if (state.uniformScale) {
                    Vec3(
                        (s.x * factor).coerceIn(0.1f, 10f),
                        (s.y * factor).coerceIn(0.1f, 10f),
                        (s.z * factor).coerceIn(0.1f, 10f)
                    )
                } else {
                    when (axis) {
                        'X' -> s.copy(x = (s.x * factor).coerceIn(0.1f, 10f))
                        'Y' -> s.copy(y = (s.y * factor).coerceIn(0.1f, 10f))
                        else -> s.copy(z = (s.z * factor).coerceIn(0.1f, 10f))
                    }
                }
                target.copy(scale = ns)
            }
        }
        replaceObject(updated)
    }

    fun dropSelectedToBed() {
        val target = _uiState.value.primarySelected ?: return
        if (target.isLocked) return
        val newPos = MeshAnalyzer.dropToBedPosition(target)
        replaceObject(target.copy(position = newPos), toast = "Dropped to bed (Z = 0.0 mm)")
    }

    fun setHollowWallMm(mm: Float) {
        _uiState.update { it.copy(hollowWallMm = mm.coerceIn(0.6f, 15f)) }
    }

    fun applyHollowShell() {
        val target = _uiState.value.primarySelected ?: return
        if (target.isLocked) return
        val wall = _uiState.value.hollowWallMm
        viewModelScope.launch(Dispatchers.Default) {
            val shelled = CsgOperations.hollowShell(target.mesh, wall)
            replaceObject(
                target.copy(mesh = shelled, name = "${target.name}_shell"),
                toast = "Hollow shell applied (${String.format("%.1f", wall)} mm)"
            )
        }
    }

    fun applyCsg(mode: CsgMode) {
        val state = _uiState.value
        val selectedList = state.objects.filter { state.selectedIds.contains(it.id) }
        if (selectedList.size < 2) {
            _uiState.update { it.copy(statusMessage = state.strings.selectTwoObjectsCsg) }
            return
        }
        val primary = selectedList[0]
        val secondary = selectedList[1]
        viewModelScope.launch(Dispatchers.Default) {
            val resultMesh = CsgOperations.booleanOp(primary, secondary, mode)
            val resultObj = SceneObject(
                name = "${mode.name.lowercase().replaceFirstChar { it.uppercase() }}_Mesh",
                typeLabel = "CSG ${mode.name}",
                mesh = resultMesh,
                colorRgb = primary.colorRgb
            )
            val remaining = state.objects.filterNot { it.id == primary.id || it.id == secondary.id }
            mutateObjects(
                remaining + resultObj,
                setOf(resultObj.id),
                toast = "${mode.name} complete"
            )
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.objects
        redoStack.addLast(current)
        val prev = undoStack.removeLast()
        updateObjectsState(prev, prev.firstOrNull()?.let { setOf(it.id) } ?: emptySet(), "Undo")
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.objects
        undoStack.addLast(current)
        val next = redoStack.removeLast()
        updateObjectsState(next, next.firstOrNull()?.let { setOf(it.id) } ?: emptySet(), "Redo")
    }

    fun toggleGridSnap() {
        updateSettings(_uiState.value.settings.copy(gridSnapEnabled = !_uiState.value.settings.gridSnapEnabled))
    }

    fun setRotateSnap(deg: Int) {
        updateSettings(_uiState.value.settings.copy(rotateSnapDeg = deg))
    }

    fun setRenderMode(mode: RenderMode) {
        updateSettings(_uiState.value.settings.copy(renderMode = mode))
    }

    fun setLanguage(lang: AppLanguage) {
        updateSettings(_uiState.value.settings.copy(language = lang))
    }

    fun setBedSize(widthMm: Float, depthMm: Float) {
        updateSettings(
            _uiState.value.settings.copy(
                bedWidthMm = widthMm.coerceIn(100f, 500f),
                bedDepthMm = depthMm.coerceIn(100f, 500f)
            )
        )
    }

    private fun updateSettings(newSettings: CadSettings) {
        val report = MeshAnalyzer.analyzePrintability(_uiState.value.objects, newSettings)
        _uiState.update { it.copy(settings = newSettings, printability = report) }
        persistAsync()
    }

    // --- SAF Import / Export / Share ---

    fun importStlFromUri(uri: Uri, fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                    StlImporter.import(stream)
                } ?: error("Cannot open STL file")
            }.onSuccess { mesh ->
                val obj = SceneObject(
                    name = fileName.substringBeforeLast('.').ifEmpty { "Imported_STL" },
                    typeLabel = "STL",
                    mesh = mesh,
                    colorRgb = nextColor()
                )
                mutateObjects(
                    _uiState.value.objects + obj,
                    setOf(obj.id),
                    toast = "Imported $fileName (${mesh.triangleCount} tris)"
                )
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "STL Import error: ${err.message}") }
            }
        }
    }

    fun importObjFromUri(uri: Uri, fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                    ObjImporter.import(stream)
                } ?: error("Cannot open OBJ file")
            }.onSuccess { mesh ->
                val obj = SceneObject(
                    name = fileName.substringBeforeLast('.').ifEmpty { "Imported_OBJ" },
                    typeLabel = "OBJ",
                    mesh = mesh,
                    colorRgb = nextColor()
                )
                mutateObjects(
                    _uiState.value.objects + obj,
                    setOf(obj.id),
                    toast = "Imported $fileName"
                )
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "OBJ Import error: ${err.message}") }
            }
        }
    }

    fun stageBlueprintFromUri(uri: Uri, fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                } ?: error("Cannot open blueprint file")
            }.onSuccess { text ->
                _uiState.update {
                    it.copy(pendingBlueprint = PendingBlueprint(fileName, text, 8f))
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "Blueprint error: ${err.message}") }
            }
        }
    }

    fun updatePendingExtrudeHeight(heightMm: Float) {
        _uiState.update { state ->
            state.copy(pendingBlueprint = state.pendingBlueprint?.copy(extrudeHeightMm = heightMm.coerceIn(1f, 120f)))
        }
    }

    fun cancelPendingBlueprint() {
        _uiState.update { it.copy(pendingBlueprint = null) }
    }

    fun confirmBlueprintExtrude() {
        val bp = _uiState.value.pendingBlueprint ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val mesh = DxfSvgExtruder.extrudeFromText(bp.content, bp.fileName, bp.extrudeHeightMm)
            val obj = SceneObject(
                name = bp.fileName.substringBeforeLast('.').ifEmpty { "Extruded_2D" },
                typeLabel = "2D→3D",
                mesh = mesh,
                colorRgb = nextColor()
            )
            _uiState.update { it.copy(pendingBlueprint = null) }
            mutateObjects(
                _uiState.value.objects + obj,
                setOf(obj.id),
                toast = "Extruded ${bp.fileName} (${bp.extrudeHeightMm.toInt()} mm)"
            )
        }
    }

    fun importProjectJsonFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() } ?: error("Cannot read JSON")
                ProjectJsonSerializer.fromJson(json)
            }.onSuccess { proj ->
                val report = MeshAnalyzer.analyzePrintability(proj.objects, proj.settings)
                undoStack.clear(); redoStack.clear()
                _uiState.update {
                    it.copy(
                        projectName = proj.projectName,
                        settings = proj.settings,
                        objects = proj.objects,
                        selectedIds = proj.objects.firstOrNull()?.let { o -> setOf(o.id) } ?: emptySet(),
                        printability = report,
                        canUndo = false,
                        canRedo = false,
                        statusMessage = "Loaded ${proj.projectName}"
                    )
                }
                persistAsync()
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "JSON Import error: ${err.message}") }
            }
        }
    }

    fun exportStlToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    BinaryStlExporter.export(_uiState.value.objects, out)
                } ?: error("Cannot open destination")
            }.onSuccess { tris ->
                _uiState.update { it.copy(statusMessage = "Exported Binary STL ($tris tris)") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "Export failed: ${err.message}") }
            }
        }
    }

    fun exportObjToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    ObjExporter.export(_uiState.value.objects, out)
                } ?: error("Cannot open destination")
            }.onSuccess { tris ->
                _uiState.update { it.copy(statusMessage = "Exported OBJ ($tris tris)") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "OBJ Export failed: ${err.message}") }
            }
        }
    }

    fun exportJsonToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val state = _uiState.value
                val json = ProjectJsonSerializer.toJson(state.projectName, state.settings, state.objects)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(json)
                } ?: error("Cannot open destination")
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Saved JSON project backup") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "JSON save failed: ${err.message}") }
            }
        }
    }

    fun shareStl(onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = _uiState.value.projectName.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(exportDir, "$safeName.stl")
            val ok = runCatching {
                FileOutputStream(file).use { out ->
                    BinaryStlExporter.export(_uiState.value.objects, out)
                }
            }.isSuccess
            if (ok) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "model/stl"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    onIntentReady(Intent.createChooser(shareIntent, "Share 3D Model (.STL)"))
                }
            } else {
                _uiState.update { it.copy(statusMessage = "Failed to prepare STL for sharing") }
            }
        }
    }

    private fun replaceObject(updated: SceneObject, toast: String? = null) {
        val state = _uiState.value
        val newList = state.objects.map { if (it.id == updated.id) updated else it }
        mutateObjects(newList, state.selectedIds, toast = toast)
    }

    private fun mutateObjects(
        newObjects: List<SceneObject>,
        newSelected: Set<String>,
        recordUndo: Boolean = true,
        toast: String? = null
    ) {
        if (recordUndo) {
            undoStack.addLast(_uiState.value.objects)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        updateObjectsState(newObjects, newSelected, toast)
    }

    private fun updateObjectsState(
        newObjects: List<SceneObject>,
        newSelected: Set<String>,
        toast: String? = null
    ) {
        val report = MeshAnalyzer.analyzePrintability(newObjects, _uiState.value.settings)
        _uiState.update {
            it.copy(
                objects = newObjects,
                selectedIds = newSelected,
                printability = report,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = toast ?: it.statusMessage
            )
        }
        persistAsync()
    }

    private fun persistAsync() {
        val snapshot = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                database.saveWorkspace(snapshot.projectName, snapshot.settings, snapshot.objects)
            }
        }
    }

    private fun snapVal(value: Float, step: Float): Float =
        if (step <= 0f) value else round(value / step) * step

    private fun nextColor(): Int {
        val c = palette[colorCursor % palette.size]
        colorCursor++
        return c
    }
}
