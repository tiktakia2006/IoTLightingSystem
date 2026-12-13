package ua.kpi.practical_example_24.di

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import ua.kpi.practical_example_23.di.Lab23Graph
import ua.kpi.practical_example_24.viewmodel.PdfGenerator
import ua.kpi.practical_example_24.viewmodel.ReportViewModel
import ua.kpi.reports.PdfReportWriter
import ua.kpi.stations.di.StationsGraph

object Lab24Graph {
    fun reports(context: Context): ReportViewModel {
        val app = context.applicationContext
        return ReportViewModel(
            repository = StationsGraph.repository,
            attachmentCounts = { Lab23Graph.store(app).list(null).groupingBy { it.stationId }.eachCount() },
            directory = { File(app.filesDir, "reports") },
            generator = PdfGenerator { document, target ->
                FileOutputStream(target).use { stream -> PdfReportWriter.write(document, stream) }
            }
        )
    }
}
