package com.studio.app.data.local

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.studio.app.engine.StoryAndJsonEngine
import com.studio.app.model.AspectRatio
import com.studio.app.model.CartesiaVoiceCategory
import com.studio.app.model.CharacterRig
import com.studio.app.model.OutfitKind
import com.studio.app.model.ProjectDocument
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MotionXRepository(
    private val dao: MotionXDao,
    private val settingsStore: SettingsStore
) {
    val settings: Flow<StudioSettings> = settingsStore.settings

    val projects: Flow<List<ProjectDocument>> = dao.observeProjects().map { list ->
        list.mapNotNull { entity ->
            runCatching { StoryAndJsonEngine.deserializeProject(entity.projectJson) }.getOrNull()
        }
    }

    val customCharacters: Flow<List<CharacterRig>> = dao.observeCustomCharacters().map { list ->
        list.map { e ->
            CharacterRig(
                id = e.id,
                name = e.name,
                role = e.role,
                isFemale = e.isFemale,
                isElder = e.isElder,
                isChild = e.isChild,
                outfitKind = runCatching { OutfitKind.valueOf(e.outfitKind) }.getOrDefault(OutfitKind.SHIRT),
                skinColor = Color(e.skinColorHex.toInt()),
                hairColor = Color(e.hairColorHex.toInt()),
                shirtColor = Color(e.shirtColorHex.toInt()),
                pantsColor = Color(e.pantsColorHex.toInt()),
                hasGlasses = e.hasGlasses,
                hasCap = e.hasCap
            )
        }
    }

    suspend fun saveProject(project: ProjectDocument) {
        val now = System.currentTimeMillis()
        val updated = project.copy(updatedAt = now)
        val json = StoryAndJsonEngine.serializeProject(updated)
        dao.upsertProject(
            ProjectEntity(
                id = updated.id,
                title = updated.title,
                mode = "CARTOON_2D",
                aspectRatio = updated.aspectRatio.label,
                sceneCount = updated.sceneCount,
                durationSec = updated.totalDurationSec,
                projectJson = json,
                updatedAt = now
            )
        )
    }

    suspend fun deleteProject(id: String) = dao.deleteProject(id)

    suspend fun saveCustomCharacter(rig: CharacterRig) {
        dao.upsertCharacter(
            CustomCharacterEntity(
                id = rig.id,
                name = rig.name,
                role = rig.role,
                isFemale = rig.isFemale,
                isElder = eIsElder(rig),
                isChild = rig.isChild,
                outfitKind = rig.outfitKind.name,
                skinColorHex = rig.skinColor.toArgb().toLong() and 0xFFFFFFFFL,
                hairColorHex = rig.hairColor.toArgb().toLong() and 0xFFFFFFFFL,
                shirtColorHex = rig.shirtColor.toArgb().toLong() and 0xFFFFFFFFL,
                pantsColorHex = rig.pantsColor.toArgb().toLong() and 0xFFFFFFFFL,
                hasGlasses = rig.hasGlasses,
                hasCap = rig.hasCap,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private fun eIsElder(rig: CharacterRig): Boolean = rig.isElder

    suspend fun deleteCustomCharacter(id: String) = dao.deleteCharacter(id)

    suspend fun setThemeMode(mode: AppThemeMode) = settingsStore.setThemeMode(mode)
    suspend fun setDarkTheme(enabled: Boolean) = settingsStore.setDarkTheme(enabled)
    suspend fun setDefaultSubtitles(enabled: Boolean) = settingsStore.setDefaultSubtitles(enabled)
    suspend fun setDefaultVoiceover(enabled: Boolean) = settingsStore.setDefaultVoiceover(enabled)
    suspend fun setDefaultRatio(ratio: AspectRatio) = settingsStore.setDefaultRatio(ratio)
    suspend fun setDefaultVoiceSpeed(speed: Float) = settingsStore.setDefaultVoiceSpeed(speed)

    suspend fun setCartesiaEnabled(enabled: Boolean) = settingsStore.setCartesiaEnabled(enabled)
    suspend fun setCartesiaApiKey(key: String) = settingsStore.setCartesiaApiKey(key)
    suspend fun setCartesiaBaseUrl(url: String) = settingsStore.setCartesiaBaseUrl(url)
    suspend fun setCartesiaModelId(modelId: String) = settingsStore.setCartesiaModelId(modelId)
    suspend fun setCartesiaApiVersion(version: String) = settingsStore.setCartesiaApiVersion(version)
    suspend fun setCartesiaVoiceId(category: CartesiaVoiceCategory, voiceId: String) =
        settingsStore.setCartesiaVoiceId(category, voiceId)
    suspend fun applyCartesiaVoiceMap(map: Map<CartesiaVoiceCategory, String>) =
        settingsStore.applyCartesiaVoiceMap(map)
}
