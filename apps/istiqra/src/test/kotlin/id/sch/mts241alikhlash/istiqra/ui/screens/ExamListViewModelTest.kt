package id.sch.mts241alikhlash.istiqra.ui.screens

import id.sch.mts241alikhlash.istiqra.MainDispatcherRule
import id.sch.mts241alikhlash.istiqra.StubExamApi
import id.sch.mts241alikhlash.istiqra.api.exam.models.MyExamDto
import id.sch.mts241alikhlash.istiqra.data.auth.httpError
import id.sch.mts241alikhlash.istiqra.data.repository.ExamCatalogRepository
import id.sch.mts241alikhlash.istiqra.myExam
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ExamListViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private fun exam(
        id: String,
        status: String,
    ) = myExam(
        id = id,
        title = "Ujian $id",
        subjectId = "Matematika",
        startsAt = "2026-11-01T01:00:00Z",
        endsAt = "2026-11-01T03:00:00Z",
        status = MyExamDto.Status.valueOf(status),
    )

    private class Api(
        var result: suspend () -> List<MyExamDto>,
    ) : StubExamApi() {
        var calls = 0

        override suspend fun listExams(): List<MyExamDto> {
            calls++
            return result()
        }
    }

    private fun viewModel(
        api: Api,
        jitter: Double = 0.0,
    ) = ExamListViewModel(ExamCatalogRepository(api, { "device-1" }), jitter = { jitter })

    private val scheduler get() = (mainRule.testDispatcher as TestDispatcher).scheduler

    private fun advance(ms: Long) {
        scheduler.advanceTimeBy(ms)
        scheduler.runCurrent()
    }

    @Test
    fun concurrent_load_calls_hit_the_repository_once() {
        val gate = CompletableDeferred<Unit>()
        val api =
            Api {
                gate.await()
                listOf(exam("e1", "OPEN"))
            }
        val vm = viewModel(api)

        vm.reload()
        vm.reload()
        vm.refresh()
        vm.reload()
        gate.complete(Unit)

        assertEquals(1, api.calls)
        assertEquals(ExamListUiState.Content(listOf(exam("e1", "OPEN"))), vm.state.value)
    }

    @Test
    fun failure_schedules_the_next_automatic_load_at_10_then_20_seconds() {
        val api = Api { throw IOException("offline") }
        viewModel(api)
        assertEquals(1, api.calls)

        advance(9_999)
        assertEquals(1, api.calls)
        advance(1)
        assertEquals(2, api.calls)

        advance(19_999)
        assertEquals(2, api.calls)
        advance(1)
        assertEquals(3, api.calls)
    }

    @Test
    fun automatic_reload_waits_for_the_scheduled_retry_after_a_failure() {
        val api = Api { throw IOException("offline") }
        val vm = viewModel(api)

        vm.reload()
        vm.reload()
        assertEquals(1, api.calls)

        advance(10_000)
        assertEquals(2, api.calls)
    }

    @Test
    fun success_resets_the_backoff_to_10_seconds() {
        val api = Api { throw IOException("offline") }
        val vm = viewModel(api)

        api.result = { listOf(exam("e1", "OPEN")) }
        advance(10_000)
        assertEquals(2, api.calls)

        api.result = { throw IOException("offline") }
        vm.refresh()
        assertEquals(3, api.calls)

        advance(9_999)
        assertEquals(3, api.calls)
        advance(1)
        assertEquals(4, api.calls)
    }

    @Test
    fun manual_refresh_bypasses_the_wait_after_a_failure() {
        val api = Api { throw IOException("offline") }
        val vm = viewModel(api)

        vm.refresh()

        assertEquals(2, api.calls)
    }

    @Test
    fun the_retry_delay_is_capped_at_60_seconds_with_jitter_up_to_20_percent() {
        assertEquals(10_000L, listRetryDelayMs(1, 0.0))
        assertEquals(12_000L, listRetryDelayMs(1, 1.0))
        assertEquals(40_000L, listRetryDelayMs(3, 0.0))
        assertEquals(60_000L, listRetryDelayMs(4, 0.0))
        assertEquals(72_000L, listRetryDelayMs(9, 1.0))
    }

    @Test
    fun list_empty_state_when_no_exams() {
        assertEquals(ExamListUiState.Empty, viewModel(Api { emptyList() }).state.value)
    }

    @Test
    fun list_content_state_when_exams_exist() {
        val exams = listOf(exam("e1", "OPEN"))
        assertEquals(ExamListUiState.Content(exams), viewModel(Api { exams }).state.value)
    }

    @Test
    fun list_error_state_on_network_failure_with_retry() {
        val api = Api { throw IOException("offline") }
        val vm = viewModel(api)

        assertEquals(
            ExamListUiState.Error("Tidak dapat terhubung ke server.", unauthorized = false),
            vm.state.value,
        )

        api.result = { listOf(exam("e1", "OPEN")) }
        vm.refresh()

        assertTrue(vm.state.value is ExamListUiState.Content)
    }

    @Test
    fun reload_replaces_a_stale_list_with_the_new_statuses() {
        val api = Api { listOf(exam("e1", "OPEN")) }
        val vm = viewModel(api)

        api.result = { listOf(exam("e1", "FINISHED")) }
        vm.reload()

        assertEquals(ExamListUiState.Content(listOf(exam("e1", "FINISHED"))), vm.state.value)
    }

    @Test
    fun reload_failure_keeps_the_last_list_with_a_notice() {
        val api = Api { listOf(exam("e1", "OPEN")) }
        val vm = viewModel(api)

        api.result = { throw IOException("offline") }
        vm.reload()

        assertEquals(
            ExamListUiState.Content(listOf(exam("e1", "OPEN")), "Tidak dapat terhubung ke server."),
            vm.state.value,
        )
    }

    @Test
    fun reload_unauthorized_drops_the_list() {
        val api = Api { listOf(exam("e1", "OPEN")) }
        val vm = viewModel(api)

        api.result = { throw httpError(401) }
        vm.reload()

        assertEquals(true, (vm.state.value as ExamListUiState.Error).unauthorized)
    }

    @Test
    fun list_error_marks_unauthorized_on_401() {
        val vm = viewModel(Api { throw httpError(401) })

        assertEquals(true, (vm.state.value as ExamListUiState.Error).unauthorized)
    }

    @Test
    fun only_open_or_in_progress_exams_selectable() {
        assertTrue(exam("a", "OPEN").isSelectable())
        assertTrue(exam("b", "IN_PROGRESS").isSelectable())
        assertFalse(exam("c", "UPCOMING").isSelectable())
        assertFalse(exam("d", "FINISHED").isSelectable())
    }

    @Test
    fun a_handed_in_exam_is_finished_while_its_window_is_still_open() {
        val handedIn = exam("a", "FINISHED").copy(lifecycle = MyExamDto.Lifecycle.OPEN)

        assertFalse(handedIn.isSelectable())
        assertFalse(handedIn.isExpandable())
        assertEquals(listOf("Selesai"), groupExams(listOf(handedIn)).map { it.title })
    }

    @Test
    fun an_open_window_still_lets_a_student_start_an_exam_not_yet_taken() {
        val open = exam("a", "UPCOMING").copy(lifecycle = MyExamDto.Lifecycle.OPEN)

        assertTrue(open.isSelectable())
        assertEquals(listOf("Bisa Dikerjakan"), groupExams(listOf(open)).map { it.title })
    }

    @Test
    fun lifecycle_finished_makes_an_open_looking_status_unstartable() {
        val finished = exam("b", "OPEN").copy(lifecycle = MyExamDto.Lifecycle.FINISHED)

        assertFalse(finished.isSelectable())
        assertFalse(finished.isExpandable())
        assertEquals(listOf("Selesai"), groupExams(listOf(finished)).map { it.title })
    }

    @Test
    fun the_exam_opened_to_a_student_is_expanded_first_else_the_soonest_upcoming() {
        val open = exam("open", "OPEN")
        val later = exam("later", "UPCOMING").copy(startsAt = "2026-11-03T01:00:00.000Z")
        val sooner = exam("sooner", "UPCOMING").copy(startsAt = "2026-11-02T01:00:00.000Z")

        assertEquals("open", nearestExamId(groupExams(listOf(later, open, sooner))))
        assertEquals("sooner", nearestExamId(groupExams(listOf(later, sooner))))
        assertEquals(null, nearestExamId(groupExams(listOf(exam("done", "FINISHED")))))
    }

    @Test
    fun an_old_server_without_lifecycle_still_uses_status() {
        assertTrue(exam("a", "OPEN").isSelectable())
        assertEquals(listOf("Selesai"), groupExams(listOf(exam("b", "FINISHED"))).map { it.title })
        assertEquals(listOf("Akan Datang"), groupExams(listOf(exam("c", "UPCOMING"))).map { it.title })
    }
}

class ExamStatusLabelTest {
    private val zone = java.util.TimeZone.getTimeZone("Asia/Jakarta")

    @org.junit.Test
    fun upcoming_shows_the_local_opening_time() {
        val label = examStatusLabel("UPCOMING", "2026-11-02T01:00:00.000Z", zone)
        org.junit.Assert.assertTrue(label, label.startsWith("Dibuka "))
        org.junit.Assert.assertTrue(label, label.contains("08.00"))
        org.junit.Assert.assertTrue(label, label.contains("2026"))
    }

    @org.junit.Test
    fun in_progress_invites_the_student_to_continue() {
        org.junit.Assert.assertEquals("Sedang berlangsung · Lanjutkan", examStatusLabel("IN_PROGRESS", "x", zone))
    }

    @org.junit.Test
    fun open_and_finished_keep_their_labels() {
        org.junit.Assert.assertEquals("Dibuka · Mulai", examStatusLabel("OPEN", "x", zone))
        org.junit.Assert.assertEquals("Selesai", examStatusLabel("FINISHED", "x", zone))
    }

    @org.junit.Test
    fun an_unreadable_start_time_falls_back_to_the_plain_label() {
        org.junit.Assert.assertEquals("Belum dibuka", examStatusLabel("UPCOMING", "bukan tanggal", zone))
    }
}

class OfflineExamMarkerTest {
    private val offline = myExam(deliveryMode = MyExamDto.DeliveryMode.OFFLINE, offlineKind = MyExamDto.OfflineKind.WRITTEN)

    @Test
    fun offline_items_are_marked() {
        assertTrue(offline.isOffline())
        assertFalse(myExam().isOffline())
        assertEquals("Offline", offline.offlineLabel())
        assertEquals(null, myExam().offlineLabel())
    }

    @Test
    fun the_kind_label_names_written_and_practical() {
        assertEquals("Written", offline.offlineKindLabel())
        assertEquals("Practical", offline.copy(offlineKind = MyExamDto.OfflineKind.PRACTICAL).offlineKindLabel())
        assertEquals(null, offline.copy(offlineKind = null).offlineKindLabel())
        assertEquals(null, myExam(offlineKind = MyExamDto.OfflineKind.WRITTEN).offlineKindLabel())
    }

    @Test
    fun an_offline_item_is_never_selectable_even_when_its_lifecycle_says_open() {
        assertEquals(MyExamDto.Lifecycle.OPEN, offline.lifecycle)
        assertFalse(offline.isSelectable())
    }

    @Test
    fun an_item_without_a_package_is_not_selectable() {
        assertFalse(myExam(hasPackage = false).isSelectable())
    }

    @Test
    fun an_online_open_item_is_selectable_with_a_package_or_from_an_old_server() {
        assertTrue(myExam(hasPackage = true).isSelectable())
        assertTrue(myExam(hasPackage = null).isSelectable())
    }

    @Test
    fun the_nearest_upcoming_item_is_never_an_offline_one() {
        val offlineSoon = myExam(id = "off", status = MyExamDto.Status.UPCOMING, startsAt = "2026-11-01T01:00:00.000Z", deliveryMode = MyExamDto.DeliveryMode.OFFLINE)
        val onlineLater = myExam(id = "on", status = MyExamDto.Status.UPCOMING, startsAt = "2026-11-05T01:00:00.000Z")
        assertEquals("on", nearestExamId(groupExams(listOf(offlineSoon, onlineLater))))
        assertEquals(null, nearestExamId(groupExams(listOf(offlineSoon))))
    }

    @Test
    fun the_package_row_is_skipped_for_offline_and_package_less_items() {
        val named = myExam(type = MyExamDto.Type.MIDTERM, subjectName = "Fikih", title = "Paket A")
        assertTrue(named.showsPackageRow())
        assertFalse(named.copy(hasPackage = false).showsPackageRow())
        assertFalse(named.copy(deliveryMode = MyExamDto.DeliveryMode.OFFLINE).showsPackageRow())
    }
}
