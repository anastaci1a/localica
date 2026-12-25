package io.github.anastaci1a.localica

import android.content.Context
import android.util.AtomicFile
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.*
import androidx.work.testing.TestListenableWorkerBuilder
import io.github.anastaci1a.localica.lastfm.*
import io.github.anastaci1a.localica.library.LibrarySnapshot
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

class LastFmWorkerTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val old = SavedLastFm("user", snapshot = LastFmSnapshot("user", 1, listOf(LastFmTrack("Old", "Song", 7)), localBaseline = emptyMap()))
    private fun controller(file: File, scope: CoroutineScope, consent: TestConsent, api: LastFmApi, time: Long) =
        LastFmController(FileLastFmStore(file), LastFmSync(api, {}), flowOf(LibrarySnapshot()), true, consent, scope, { time })
    private fun worker(controller: LastFmController, id: UUID, notifications: MutableList<ForegroundInfo> = CopyOnWriteArrayList(),
        pages: MutableList<Data> = CopyOnWriteArrayList(), fullRescan: Boolean = true, kind: String = "Full rescan"): LastFmWorker =
        TestListenableWorkerBuilder<LastFmWorker>(context).setId(id)
            .setInputData(workDataOf(LastFmWork.USERNAME to "user", LastFmWork.FULL_RESCAN to fullRescan))
            .setTags(listOf(LastFmWork.KIND + kind))
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker =
                    LastFmWorker(appContext, workerParameters, LastFmWorkRuntime { controller })
            }).setForegroundUpdater { _, _, info ->
                notifications += info
                CallbackToFutureAdapter.getFuture<Void> { it.set(null); "foreground recorded" }
            }.setProgressUpdater { _, _, data ->
                pages += data
                CallbackToFutureAdapter.getFuture<Void> { it.set(null); "progress recorded" }
            }.build()
    private val ForegroundInfo.title get() = notification.extras.getCharSequence("android.title")?.toString()
    private fun dispose(file: File) {
        file.delete(); File(file.path + ".bak").delete(); File(file.path + ".new").delete()
    }
    /** Runs [body] with a store file and a controller scope that are both gone afterwards. */
    private fun workerTest(name: String, body: suspend CoroutineScope.(File, CoroutineScope) -> Unit) = runBlocking<Unit> {
        val file = File(context.cacheDir, "lastfm-$name-${UUID.randomUUID()}.json")
        try { withTestScope { body(file, it) } } finally { dispose(file) }
    }
    /** Recreates the worker, controller and AtomicFile reader using only persisted bytes and WorkManager's request UUID. */
    private suspend fun assertResumes(file: File, scope: CoroutineScope, worker: (LastFmController) -> LastFmWorker) {
        val reopened = controller(file, scope, TestConsent(), LastFmApi { _, page ->
            LastFmPage(page, 1, listOf(LastFmTrack("New", "Complete", 200))) }, 100_001)
        assertEquals(ListenableWorker.Result.success(), worker(reopened).doWork())
        assertEquals("Complete", FileLastFmStore(file).read().snapshot!!.tracks.single().title)
        assertNull(FileLastFmStore(file).read().activeAttempt)
    }

    @Test fun interruptedWorkerReopensOnlyTheCompleteSnapshotAndResumesItsDurableAttempt() = workerTest("worker") { file, scope ->
        val id = UUID.randomUUID(); val notifications = CopyOnWriteArrayList<ForegroundInfo>(); val pages = CopyOnWriteArrayList<Data>()
        val second = CompletableDeferred<LastFmPage>(); val consent = TestConsent()
        FileLastFmStore(file).write(old)
        val first = controller(file, scope, consent, LastFmApi { _, page -> if (page == 1)
            LastFmPage(1, 2, listOf(LastFmTrack("New", "First", 90))) else second.await() }, 100_000)
        val work = async(Dispatchers.IO) { worker(first, id, notifications, pages).doWork() }
        withTimeout(5000) { first.state.first { it.progress?.page == 1 } }
        withTimeout(5000) { while (notifications.none { it.notification.extras.getCharSequence("android.text")?.contains("50%") == true }) delay(10) }
        assertEquals(old.snapshot, FileLastFmStore(file).read().snapshot)
        assertEquals(id.toString(), FileLastFmStore(file).read().activeAttempt)
        assertEquals(1, pages.last().getInt("songs", -1))
        work.cancelAndJoin(); scope.cancel()
        withTestScope { resumedScope -> assertResumes(file, resumedScope) { worker(it, id, notifications, pages) } }
        assertTrue(notifications.any { it.notification.extras.getCharSequence("android.text")?.contains("100%") == true })
    }

    @Test fun interruptedAtomicWriteRecoversThePreviousSnapshotAfterReopen() = workerTest("crash") { file, _ ->
        FileLastFmStore(file).write(old)
        // Model death after bytes reach disk but before AtomicFile.finishWrite; neither finishWrite nor failWrite runs.
        val interrupted = AtomicFile(file).startWrite()
        interrupted.write("{partial".toByteArray()); interrupted.fd.sync(); interrupted.close()
        assertEquals(old, FileLastFmStore(file).read())
    }

    @Test fun aQueuedWorkerLeavesUnreadDataUntouchedAndRequestsNothing() = workerTest("unread") { file, scope ->
        var calls = 0
        file.writeText("{truncated")
        val controller = controller(file, scope, TestConsent(), LastFmApi { _, _ -> calls++; error("No network") }, 100_000)
        assertEquals(ListenableWorker.Result.failure(), worker(controller, UUID.randomUUID(), fullRescan = false).doWork())
        assertEquals("{truncated", file.readText()); assertEquals(0, calls)
        assertTrue(controller.state.value.unread)
    }

    @Test fun onlyAMissingFileReadsAsEmpty() = workerTest("missing") { file, _ ->
        assertEquals(SavedLastFm(), FileLastFmStore(file).read())
        assertTrue(file.mkdir())
        assertTrue(runCatching { FileLastFmStore(file).read() }.isFailure)
    }

    @Test fun revokingConsentCancelsAWorkerAndNeverPublishesItsPartialPages() = workerTest("cancel") { file, scope ->
        val consent = TestConsent()
        var calls = 0
        val secondEntered = CompletableDeferred<Unit>()
        FileLastFmStore(file).write(old)
        val controller = controller(file, scope, consent, LastFmApi { _, page -> calls++
            if (page == 1) LastFmPage(1, 2, listOf(LastFmTrack("New", "First", 99))) else { secondEntered.complete(Unit); awaitCancellation() } }, 100_000)
        val work = async(Dispatchers.IO) { worker(controller, UUID.randomUUID()).doWork() }
        withTimeout(5000) { controller.state.first { it.progress?.page == 1 } }
        withTimeout(5000) { secondEntered.await() }
        consent.setAllowed(false)
        withTimeout(5000) { work.join() }
        assertTrue(work.isCancelled)
        assertEquals(old.snapshot, FileLastFmStore(file).read().snapshot)
        val before = calls
        assertEquals(ListenableWorker.Result.failure(), worker(controller, UUID.randomUUID()).doWork())
        assertEquals(before, calls)
    }
    /** The ordinary suite executes both phases. The host proof runs seed → force-stop → resume in separate app processes. */
    @Test fun durableAttemptCanBeResumedAfterAppProcessDeath() = runBlocking {
        val phase = InstrumentationRegistry.getArguments().getString("lastfmDeathPhase")
        require(phase == null || phase == "seed" || phase == "resume")
        val file = File(context.cacheDir, if (phase == null) "lastfm-death-${UUID.randomUUID()}.json" else "lastfm-death-probe.json")
        val receipt = File(file.path + ".receipt")
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val resumedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            if (phase != "resume") {
                FileLastFmStore(file).write(old)
                val first = controller(file, firstScope, TestConsent(), LastFmApi { _, page -> if (page == 1)
                    LastFmPage(1, 2, listOf(LastFmTrack("New", "Partial", 99))) else awaitCancellation() }, 100_000)
                val id = UUID.randomUUID()
                firstScope.launch { worker(first, id).doWork() }
                withTimeout(5000) { first.state.first { it.progress?.page == 1 } }
                assertEquals(old.snapshot, FileLastFmStore(file).read().snapshot)
                receipt.writeText(org.json.JSONObject().put("id", id.toString()).put("pid", android.os.Process.myPid()).toString())
                if (phase == "seed") {
                    android.util.Log.i("LastFmProcessDeath", "seed pid=${android.os.Process.myPid()} attempt=$id; previous snapshot intact")
                    return@runBlocking
                }
                firstScope.cancel()
            }
            val seed = org.json.JSONObject(receipt.readText())
            if (phase == "resume") assertNotEquals("The host must kill the seeded process before resume", seed.getInt("pid"), android.os.Process.myPid())
            val saved = FileLastFmStore(file).read()
            assertEquals(old.snapshot, saved.snapshot); assertEquals(seed.getString("id"), saved.activeAttempt)
            assertResumes(file, resumedScope) { worker(it, UUID.fromString(seed.getString("id"))) }
            android.util.Log.i("LastFmProcessDeath", "resumed seedPid=${seed.getInt("pid")} pid=${android.os.Process.myPid()}; atomic completion verified")
        } finally {
            // Explicit seed leaves the blocked worker and its durable files for the host to kill, without graceful cancellation.
            if (phase != "seed") { firstScope.cancel(); resumedScope.cancel(); dispose(file); receipt.delete() }
        }
    }

    @Test fun fullRescanWorkUsesCompletePagingAndPublishesLiveNotificationCounts() = workerTest("full") { file, scope ->
        val notifications = CopyOnWriteArrayList<ForegroundInfo>(); val pages = CopyOnWriteArrayList<Data>()
        var fullCalls = 0; var recentCalls = 0
        FileLastFmStore(file).write(old.copy(snapshot = old.snapshot!!.copy(refreshBoundarySeconds = 1)))
        val api = object : LastFmApi {
            override suspend fun page(username: String, number: Int): LastFmPage {
                fullCalls++
                return LastFmPage(1, 1, listOf(LastFmTrack("Artist", "Complete", 9, album = "Album")))
            }
            override suspend fun recent(username: String, number: Int, from: Long, through: Long): LastFmRecentPage {
                recentCalls++; error("Full rescan must not use recent history")
            }
        }
        val controller = controller(file, scope, TestConsent(), api, 100_000)
        assertEquals(ListenableWorker.Result.success(), worker(controller, UUID.randomUUID(), notifications, pages).doWork())
        assertEquals(1, fullCalls); assertEquals(0, recentCalls)
        assertEquals(1, pages.last().getInt("songs", -1))
        assertEquals(1, pages.last().getInt("artists", -1))
        assertEquals(1, pages.last().getInt("albums", -1))
        assertEquals(100, pages.last().getInt("percent", -1))
        assertTrue(notifications.last().notification.extras.getCharSequence("android.text")!!.contains("1 song · 1 artist · 1 album"))
        assertEquals("Full rescan", notifications.last().title)
        assertNotNull(notifications.last().notification.contentIntent)
    }

    @Test fun aRefreshIsNamedWhileQueuedAndStopsWithoutAnArchive() = workerTest("refresh") { file, scope ->
        val notifications = CopyOnWriteArrayList<ForegroundInfo>()
        val controller = controller(file, scope, TestConsent(), LastFmApi { _, _ -> error("A refresh never pages") }, 100_000)
        assertEquals(ListenableWorker.Result.failure(), worker(controller, UUID.randomUUID(), notifications, fullRescan = false, kind = "Refreshing").doWork())
        assertEquals("Refreshing", notifications.first().title)
        assertTrue(controller.state.value.problem.orEmpty().startsWith("There is no archive")); assertFalse(file.exists())
        val app = context.applicationContext as LocalicaApplication; val manager = WorkManager.getInstance(app)
        try {
            manager.cancelUniqueWork(LastFmWork.NAME).result.get()
            LastFmWork(app).enqueue("user", false, "Refreshing")
            assertEquals("Refreshing", LastFmWork.kind(manager.getWorkInfosForUniqueWork(LastFmWork.NAME).get().single().tags))
        } finally { manager.cancelUniqueWork(LastFmWork.NAME).result.get() }
    }

    /** [controller] has no background here. Its cancel would be a third stop, so only the two in the controller itself are proven. */
    @Test fun deletingDuringAWorkerSyncLeavesNoSongNameInAnyFile() {
        for (fullRescan in listOf(false, true)) workerTest("delete") { file, scope ->
            val asked = CompletableDeferred<Unit>(); val answer = CompletableDeferred<Unit>()
            FileLastFmStore(file).write(old)
            val controller = controller(file, scope, TestConsent(), object : LastFmApi {
                override suspend fun page(username: String, number: Int): LastFmPage {
                    asked.complete(Unit); answer.await(); return LastFmPage(1, 1, old.snapshot!!.tracks)
                }
                override suspend fun recent(username: String, number: Int, from: Long, through: Long) = LastFmRecentPage(1, 1, listOf(LastFmRecentTrack("Old", "Song", 50)))
                override suspend fun info(username: String, track: LastFmTrack): LastFmTrack { asked.complete(Unit); answer.await(); return track }
            }, 100_000)
            val work = async(Dispatchers.IO) { worker(controller, UUID.randomUUID(), fullRescan = fullRescan).doWork() }
            withTimeout(5000) { asked.await() }
            controller.deleteSyncedData()
            withTimeout(5000) { controller.state.first { it.saved.snapshot == null } }
            answer.complete(Unit); withTimeout(5000) { work.join() }
            val files = file.parentFile!!.listFiles()!!.filter { it.name.startsWith(file.nameWithoutExtension) }
            assertTrue(file in files); files.forEach { assertFalse(it.name, it.readText().contains("Song")) }
        }
    }
}
