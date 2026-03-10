package com.openearable.api.project.application.service

import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.factories.TestDataFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.MoveRecordingRequest
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.Optional
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@DisplayName("ProjectService - Move Recordings Tests")
class ProjectServiceMoveRecordingsTest : BaseServiceTest() {

    private val projectRepository = mockk<ProjectRepository>()
    private val recordingRepository = mockk<RecordingRepository>()
    private val storageClient = mockk<StorageClient>()
    private val userRepository = mockk<UserRepository>()

    private val projectService = ProjectService(
        projectRepository = projectRepository,
        recordingRepository = recordingRepository,
        storageClient = storageClient,
        userRepository = userRepository,
    )

    // ==================== Helper Methods ====================

    private fun setupProjectFound(project: ProjectEntity) {
        every { projectRepository.findById(project.projectId) } returns Optional.of(project)
    }

    private fun setupProjectNotFound(projectId: String) {
        every { projectRepository.findById(projectId) } returns Optional.empty()
    }

    private fun setupSaveProjectReturnsInput() {
        every { projectRepository.save(any()) } answers { firstArg<ProjectEntity>() }
    }

    private fun setupRecordingsFound(recordings: List<RecordingEntity>) {
        every { recordingRepository.findAllById(any()) } returns recordings
    }

    private fun setupSaveAllRecordingsReturnsInput() {
        every { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) } answers {
            firstArg<Iterable<RecordingEntity>>().toList()
        }
    }

    /**
     * The moveRecordings method calls mapRecordingEntitiesToDtos, which uses
     * storageClient.generateGetUrl for thumbnailKey. This helper stubs that for recordings
     * that have a thumbnailKey.
     */
    private fun setupThumbnailResolution(vararg recordings: RecordingEntity) {
        recordings.forEach { recording ->
            if (recording.thumbnailKey != null) {
                every { storageClient.generateGetUrl(recording.thumbnailKey!!) } returns
                    "https://s3.example.com/${recording.thumbnailKey}"
            }
        }
    }

    // ==================== Move to Different Project Tests ====================

    @Nested
    @DisplayName("MoveRecordingsToDifferentProject")
    inner class MoveRecordingsToDifferentProjectTests {

        @Test
        @DisplayName("1 - Should move recordings between two projects successfully")
        fun testMoveRecordingsSuccess() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-1", "rec-2"),
            )
            val targetProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-existing"),
            )
            val recording1 = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = userId,
            )
            val recording2 = TestDataFactory.createRecording(
                recordingId = "rec-2",
                projectId = sourceProject.projectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording1, recording2))
            setupProjectFound(sourceProject)
            setupProjectFound(targetProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording1, recording2)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1", "rec-2"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isRight() shouldBe true
            val dtos = result.getOrNull()!!
            dtos.size shouldBe 2
            dtos.all { it.projectId == targetProject.projectId } shouldBe true

            // Verify source project was saved with recordings removed
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.projectId == sourceProject.projectId &&
                    !entity.recordingIds.contains("rec-1") &&
                    !entity.recordingIds.contains("rec-2")
            }) }
            // Verify target project was saved with recordings added
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.projectId == targetProject.projectId &&
                    entity.recordingIds.contains("rec-1") &&
                    entity.recordingIds.contains("rec-2") &&
                    entity.recordingIds.contains("rec-existing")
            }) }
            verify(exactly = 1) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }

        @Test
        @DisplayName("2 - Implementation does NOT filter by UploadStatus for move (unlike duplicate)")
        fun testMoveDoesNotFilterByUploadStatus() {
            // NOTE: The moveRecordings implementation does NOT filter by UploadStatus.
            // All recordings returned by findAllById are moved regardless of their status.
            // This is different from duplicateProjectRecordings which filters COMPLETED only.
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-pending", "rec-completed"),
            )
            val targetProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = emptyList(),
            )
            val pendingRecording = TestDataFactory.createRecording(
                recordingId = "rec-pending",
                projectId = sourceProject.projectId,
                userId = userId,
            ).also { it.uploadStatus = RecordingEntity.UploadStatus.PENDING }
            val completedRecording = TestDataFactory.createRecording(
                recordingId = "rec-completed",
                projectId = sourceProject.projectId,
                userId = userId,
            ).also { it.uploadStatus = RecordingEntity.UploadStatus.COMPLETED }

            setupRecordingsFound(listOf(pendingRecording, completedRecording))
            setupProjectFound(sourceProject)
            setupProjectFound(targetProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(pendingRecording, completedRecording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-pending", "rec-completed"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert - both recordings are moved regardless of upload status
            result.isRight() shouldBe true
            val dtos = result.getOrNull()!!
            dtos.size shouldBe 2
            verify(exactly = 1) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }

        @Test
        @DisplayName("3 - Should return NotAllowedError when user lacks write access to source project")
        fun testNoWriteAccessToSourceProject() {
            // Arrange - user is a VIEWER on the source project (hasWriteAccess returns false for VIEWER)
            val ownerId = IdGenerator.generateId("usr")
            val viewerId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = ownerId,
                recordingIds = listOf("rec-1"),
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )
            val targetProject = TestDataFactory.createProject(
                ownerId = viewerId,
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = ownerId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(sourceProject)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, viewerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            result.leftOrNull()!!.message shouldContain "write access"
            result.leftOrNull()!!.message shouldContain "from"
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(exactly = 0) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }

        @Test
        @DisplayName("3b - Should return NotAllowedError when user is not a member of source project")
        fun testNotMemberOfSourceProject() {
            // Arrange - user is not in the source project users list at all
            val ownerId = IdGenerator.generateId("usr")
            val strangerId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = ownerId,
                recordingIds = listOf("rec-1"),
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = ownerId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(sourceProject)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = IdGenerator.generateId("prj"),
            )

            // Act
            val result = projectService.moveRecordings(request, strangerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            result.leftOrNull()!!.message shouldContain "write access"
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("4 - Should return NotAllowedError when user lacks write access to target project")
        fun testNoWriteAccessToTargetProject() {
            // Arrange - user has write access to source but is VIEWER on target
            val ownerId = IdGenerator.generateId("usr")
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-1"),
            )
            val targetProject = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(sourceProject)
            setupProjectFound(targetProject)
            setupSaveProjectReturnsInput()
            setupThumbnailResolution(recording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            result.leftOrNull()!!.message shouldContain "write access"
            result.leftOrNull()!!.message shouldContain "to"
            verify(exactly = 0) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }

        @Test
        @DisplayName("5 - Recording not in source project's recordingIds is still moved (implementation only checks write access, not membership)")
        fun testRecordingNotInSourceProjectRecordingIds() {
            // NOTE: The implementation does NOT verify that the recording IDs are in the
            // source project's recordingIds list. It only checks that the recording's projectId
            // matches a project and that the user has write access. The minus operation on
            // recordingIds just removes what it can — if the ID isn't there, nothing happens.
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = emptyList(), // recording not in the list
            )
            val targetProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = emptyList(),
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-orphan",
                projectId = sourceProject.projectId, // points to source project
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(sourceProject)
            setupProjectFound(targetProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-orphan"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert - still succeeds; the implementation doesn't validate membership in recordingIds
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.save(match { it.projectId == sourceProject.projectId }) }
            verify(exactly = 1) { projectRepository.save(match { it.projectId == targetProject.projectId }) }
        }

        @Test
        @DisplayName("6 - Should return NotFoundError when target project does not exist")
        fun testTargetProjectNotFound() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-1"),
            )
            val targetProjectId = IdGenerator.generateId("prj")
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(sourceProject)
            setupProjectNotFound(targetProjectId)
            setupSaveProjectReturnsInput()

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = targetProjectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain targetProjectId
            // Note: source project IS saved (recordings removed) before target is checked
            verify(exactly = 1) { projectRepository.save(match { it.projectId == sourceProject.projectId }) }
            verify(exactly = 0) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }

        @Test
        @DisplayName("7 - Project recording ID lists are updated correctly (removed from source, added to target)")
        fun testRecordingIdListsUpdatedCorrectly() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-1", "rec-2", "rec-stay"),
            )
            val targetProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-already-there"),
            )
            val recording1 = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = userId,
            )
            val recording2 = TestDataFactory.createRecording(
                recordingId = "rec-2",
                projectId = sourceProject.projectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording1, recording2))
            setupProjectFound(sourceProject)
            setupProjectFound(targetProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording1, recording2)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1", "rec-2"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isRight() shouldBe true
            // Source project should still have "rec-stay" but not "rec-1" or "rec-2"
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.projectId == sourceProject.projectId &&
                    entity.recordingIds == listOf("rec-stay")
            }) }
            // Target project should have "rec-already-there", "rec-1", "rec-2"
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.projectId == targetProject.projectId &&
                    entity.recordingIds.containsAll(listOf("rec-already-there", "rec-1", "rec-2"))
            }) }
        }
    }

    // ==================== Move to Unassigned Tests ====================

    @Nested
    @DisplayName("MoveRecordingsToUnassigned")
    inner class MoveRecordingsToUnassignedTests {

        @Test
        @DisplayName("8 - Should move recordings to unassigned (null targetProjectId) successfully")
        fun testMoveToUnassignedSuccess() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-1", "rec-2"),
            )
            val recording1 = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = userId,
            )
            val recording2 = TestDataFactory.createRecording(
                recordingId = "rec-2",
                projectId = sourceProject.projectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording1, recording2))
            setupProjectFound(sourceProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording1, recording2)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1", "rec-2"),
                targetProjectId = null,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isRight() shouldBe true
            val dtos = result.getOrNull()!!
            dtos.size shouldBe 2
            // The recordings should have null projectId after the move
            dtos.all { it.projectId == null } shouldBe true
            verify(exactly = 1) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }

        @Test
        @DisplayName("9 - Recording IDs are removed from the source project's recording list")
        fun testRecordingIdsRemovedFromSourceOnMoveToUnassigned() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-1", "rec-keep"),
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(sourceProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = null,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.projectId == sourceProject.projectId &&
                    entity.recordingIds == listOf("rec-keep")
            }) }
        }

        @Test
        @DisplayName("10 - Recording entities have projectId set to null after move to unassigned")
        fun testRecordingEntitiesHaveNullProjectId() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-1"),
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(sourceProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = null,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isRight() shouldBe true
            // After the move, the recording entity's projectId should be mutated to null
            recording.projectId shouldBe null
            verify(exactly = 1) { recordingRepository.saveAll(match<Iterable<RecordingEntity>> { entities ->
                entities.all { it.projectId == null }
            }) }
        }

        @Test
        @DisplayName("8b - Should move already-unassigned recordings to unassigned (no-op on project side)")
        fun testMoveUnassignedRecordingsToUnassigned() {
            // NOTE: If recordings have projectId == null, projectOwnedRecordings is empty,
            // so no source project is looked up. The recordings just get saveAll'd with null projectId.
            val userId = IdGenerator.generateId("usr")
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = null, // already unassigned
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = null,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isRight() shouldBe true
            // No project save should occur since no source project was involved
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(exactly = 1) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }
    }

    // ==================== Error Cases ====================

    @Nested
    @DisplayName("ErrorCases")
    inner class ErrorCaseTests {

        @Test
        @DisplayName("11 - Should return empty list when no recordings are found by IDs")
        fun testRecordingsNotFound() {
            // NOTE: The implementation calls recordingRepository.findAllById which returns
            // an empty iterable if none are found (it does NOT throw). With no recordings,
            // projectOwnedRecordings is empty, and with null target, saveAll is called with
            // an empty list. The result is an empty RecordingDto list (success, not error).
            val userId = IdGenerator.generateId("usr")

            setupRecordingsFound(emptyList())
            setupSaveAllRecordingsReturnsInput()

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-nonexistent"),
                targetProjectId = null,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert - the implementation returns success with an empty list, not an error
            result.isRight() shouldBe true
            result.getOrNull()!!.size shouldBe 0
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("12 - Should return BadRequestError when recordings span multiple source projects")
        fun testMultipleSourceProjectsError() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId1 = IdGenerator.generateId("prj")
            val projectId2 = IdGenerator.generateId("prj")
            val recording1 = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = projectId1,
                userId = userId,
            )
            val recording2 = TestDataFactory.createRecording(
                recordingId = "rec-2",
                projectId = projectId2,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording1, recording2))

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1", "rec-2"),
                targetProjectId = IdGenerator.generateId("prj"),
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
            result.leftOrNull()!!.message shouldContain "do not all belong to the same source project"
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(exactly = 0) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }

        @Test
        @DisplayName("13 - Implementation does NOT explicitly prevent moving to the same project (source == target)")
        fun testMoveToSameProject() {
            // NOTE: The implementation does not check if targetProjectId == sourceProjectId.
            // It will remove from source recordingIds and then add to target recordingIds.
            // Since source and target are the same entity object (looked up twice but the first
            // save mutates it), the behavior depends on the repository implementation.
            // In practice, findById is called twice, but the first call's result is saved
            // before the second call. With mocks, the second findById returns the original state.
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = userId,
                recordingIds = listOf("rec-1"),
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = projectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(project)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert - no explicit validation prevents this
            result.isRight() shouldBe true
            // The project save is called twice: once for source removal, once for target addition
            verify(exactly = 2) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("11b - Source project referenced by recording does not exist -> InternalError (IllegalStateException caught)")
        fun testSourceProjectReferencedByRecordingNotFound() {
            // NOTE: If a recording has a projectId that doesn't correspond to an existing project,
            // the orElseThrow throws IllegalStateException, which is caught by Either.catch
            // and mapped to ResourceError.InternalError.
            val userId = IdGenerator.generateId("usr")
            val phantomProjectId = IdGenerator.generateId("prj")
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = phantomProjectId,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectNotFound(phantomProjectId)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = IdGenerator.generateId("prj"),
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert - IllegalStateException is caught by Either.catch and mapped to InternalError
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("12b - Mix of project-owned and unassigned recordings from single source works fine")
        fun testMixOfProjectOwnedAndUnassignedRecordings() {
            // NOTE: The implementation separates projectOwnedRecordings (projectId != null)
            // from unassigned ones. Only project-owned recordings trigger source project lookup.
            // All recordings are moved to the target.
            val userId = IdGenerator.generateId("usr")
            val sourceProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = listOf("rec-1"),
            )
            val targetProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = emptyList(),
            )
            val projectRecording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = sourceProject.projectId,
                userId = userId,
            )
            val unassignedRecording = TestDataFactory.createRecording(
                recordingId = "rec-unassigned",
                projectId = null,
                userId = userId,
            )

            setupRecordingsFound(listOf(projectRecording, unassignedRecording))
            setupProjectFound(sourceProject)
            setupProjectFound(targetProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(projectRecording, unassignedRecording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1", "rec-unassigned"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isRight() shouldBe true
            val dtos = result.getOrNull()!!
            dtos.size shouldBe 2
            dtos.all { it.projectId == targetProject.projectId } shouldBe true
            // Source project saved (recording removed)
            verify(exactly = 1) { projectRepository.save(match { it.projectId == sourceProject.projectId }) }
            // Target project saved (both recordings added)
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.projectId == targetProject.projectId &&
                    entity.recordingIds.contains("rec-1") &&
                    entity.recordingIds.contains("rec-unassigned")
            }) }
        }

        @Test
        @DisplayName("13b - Moving unassigned recordings to a target project (no source project involved)")
        fun testMoveUnassignedRecordingsToProject() {
            // Arrange - recordings have no projectId, so no source project is looked up
            val userId = IdGenerator.generateId("usr")
            val targetProject = TestDataFactory.createProject(
                ownerId = userId,
                recordingIds = emptyList(),
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = null,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(targetProject)
            setupSaveProjectReturnsInput()
            setupSaveAllRecordingsReturnsInput()
            setupThumbnailResolution(recording)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isRight() shouldBe true
            val dtos = result.getOrNull()!!
            dtos.size shouldBe 1
            dtos.first().projectId shouldBe targetProject.projectId
            // Only target project is saved (no source)
            verify(exactly = 1) { projectRepository.save(match { it.projectId == targetProject.projectId }) }
            verify(exactly = 1) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }

        @Test
        @DisplayName("4b - User lacks write access to target project when moving unassigned recordings")
        fun testNoWriteAccessToTargetForUnassignedRecordings() {
            // Arrange - recording has no projectId, so no source project check.
            // But user is VIEWER on target project.
            val ownerId = IdGenerator.generateId("usr")
            val viewerId = IdGenerator.generateId("usr")
            val targetProject = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = null,
                userId = viewerId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectFound(targetProject)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = targetProject.projectId,
            )

            // Act
            val result = projectService.moveRecordings(request, viewerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            result.leftOrNull()!!.message shouldContain "write access"
            result.leftOrNull()!!.message shouldContain "to"
            verify(exactly = 0) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("6b - Target project does not exist when moving unassigned recordings")
        fun testTargetNotFoundForUnassignedRecordings() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val targetProjectId = IdGenerator.generateId("prj")
            val recording = TestDataFactory.createRecording(
                recordingId = "rec-1",
                projectId = null,
                userId = userId,
            )

            setupRecordingsFound(listOf(recording))
            setupProjectNotFound(targetProjectId)

            val request = MoveRecordingRequest(
                recordingIds = listOf("rec-1"),
                targetProjectId = targetProjectId,
            )

            // Act
            val result = projectService.moveRecordings(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain targetProjectId
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(exactly = 0) { recordingRepository.saveAll(any<Iterable<RecordingEntity>>()) }
        }
    }
}

