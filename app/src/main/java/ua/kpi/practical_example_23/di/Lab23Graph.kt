package ua.kpi.practical_example_23.di

import android.content.Context
import java.io.File
import ua.kpi.attachments.AttachmentStore
import ua.kpi.attachments.FileAttachmentStore
import ua.kpi.attachments.PhotoProcessor
import ua.kpi.practical_example_23.viewmodel.AttachmentsViewModel
import ua.kpi.stations.di.StationsGraph

object Lab23Graph {

    @Volatile
    private var sharedStore: AttachmentStore? = null

    fun store(context: Context): AttachmentStore =
        sharedStore ?: synchronized(this) {
            sharedStore ?: FileAttachmentStore(File(context.applicationContext.filesDir, "attachments"))
                .also { sharedStore = it }
        }

    fun attachments(context: Context): AttachmentsViewModel = AttachmentsViewModel(
        repository = StationsGraph.repository,
        store = store(context),
        imageProcessor = PhotoProcessor
    )
}
