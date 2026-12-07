package com.contoh.editor.data

import com.contoh.editor.domain.Project
import com.contoh.editor.domain.ProjectSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Tanda tangan sama dengan rencana di architecture.md. Implementasi M1 di memori;
 * M2 menggantinya dengan Room tanpa mengubah kode layar.
 */
interface ProjectRepository {
    fun observeAll(): Flow<List<ProjectSummary>>
    suspend fun load(id: String): Project?
    suspend fun save(project: Project)
    suspend fun delete(id: String)
}

object InMemoryProjectRepository : ProjectRepository {
    private val store = MutableStateFlow<Map<String, Project>>(emptyMap())

    override fun observeAll(): Flow<List<ProjectSummary>> = store.map { m ->
        m.values.map { ProjectSummary(it.id, it.name, it.totalDurationMs) }
    }
    override suspend fun load(id: String) = store.value[id]
    override suspend fun save(project: Project) { store.value = store.value + (project.id to project) }
    override suspend fun delete(id: String) { store.value = store.value - id }
}
