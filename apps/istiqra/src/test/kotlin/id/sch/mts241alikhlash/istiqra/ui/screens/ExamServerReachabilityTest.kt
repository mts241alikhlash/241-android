package id.sch.mts241alikhlash.istiqra.ui.screens

import id.sch.mts241alikhlash.istiqra.EmptyQuestionDao
import id.sch.mts241alikhlash.istiqra.InMemoryAnswerDao
import id.sch.mts241alikhlash.istiqra.MainDispatcherRule
import id.sch.mts241alikhlash.istiqra.StubExamApi
import id.sch.mts241alikhlash.istiqra.api.exam.models.PaperQuestionDto
import id.sch.mts241alikhlash.istiqra.api.exam.models.SaveAnswersBatchDto
import id.sch.mts241alikhlash.istiqra.api.exam.models.SaveAnswersBatchResultDto
import id.sch.mts241alikhlash.istiqra.batchAck
import id.sch.mts241alikhlash.istiqra.choices
import id.sch.mts241alikhlash.istiqra.data.model.AnswerPayload
import id.sch.mts241alikhlash.istiqra.data.repository.ExamRepository
import id.sch.mts241alikhlash.istiqra.paperOf
import id.sch.mts241alikhlash.istiqra.testClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ExamServerReachabilityTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class Api : StubExamApi() {
        var networkDown = false
        var batchCalls = 0

        override suspend fun getQuestions(sessionId: String) = paperOf(listOf(PaperQuestionDto("q1", 1, PaperQuestionDto.Type.MULTIPLE_CHOICE, "x", 1.0, choices("a", "b"))))

        override suspend fun getAnswers(sessionId: String) = emptyList<id.sch.mts241alikhlash.istiqra.api.exam.models.SavedAnswerDto>()

        override suspend fun saveAnswersBatch(
            sessionId: String,
            request: SaveAnswersBatchDto,
        ): SaveAnswersBatchResultDto {
            batchCalls++
            if (networkDown) throw IOException("timeout")
            return batchAck(request)
        }
    }

    private fun TestScope.newViewModel(
        api: Api,
        hasValidatedNetwork: Boolean = true,
    ) = ExamViewModel(
        repository = ExamRepository(api, InMemoryAnswerDao(), EmptyQuestionDao(), now = { testScheduler.currentTime }),
        sessionId = "s1",
        deadline = 60 * 60 * 1000L,
        clock = testClock(testScheduler),
        hasValidatedNetwork = { hasValidatedNetwork },
    )

    private fun TestScope.answerAndSync(vm: ExamViewModel) {
        vm.selectAnswer("q1", AnswerPayload.Choice("A"))
        advanceTimeBy(ExamViewModel.SYNC_DEBOUNCE_MS + 100)
        runCurrent()
    }

    @Test
    fun `a network failure on sync marks the server unreachable and the next success clears it`() =
        runTest {
            val api = Api().apply { networkDown = true }
            val vm = newViewModel(api)
            runCurrent()

            answerAndSync(vm)
            assertTrue(vm.uiState.value.serverUnreachable)

            api.networkDown = false
            answerAndSync(vm)
            assertFalse(vm.uiState.value.serverUnreachable)
        }

    @Test
    fun `a network failure without a validated network does not mark the server unreachable`() =
        runTest {
            val api = Api().apply { networkDown = true }
            val vm = newViewModel(api, hasValidatedNetwork = false)
            runCurrent()

            answerAndSync(vm)
            assertFalse(vm.uiState.value.serverUnreachable)
            assertTrue(api.batchCalls > 0)
        }
}
