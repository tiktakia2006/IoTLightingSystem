package ua.kpi.practical_example_25.di

import android.content.Context
import java.io.File
import ua.kpi.diagnostics.EnvironmentChecks
import ua.kpi.diagnostics.LogicChecks
import ua.kpi.practical_example_25.viewmodel.QualitySuite
import ua.kpi.practical_example_25.viewmodel.QualityViewModel

object Lab25Graph {
    fun quality(context: Context): QualityViewModel {
        val app = context.applicationContext
        return QualityViewModel(
            checks = { suite ->
                val work = File(app.cacheDir, "selfcheck").apply { mkdirs() }
                when (suite) {
                    QualitySuite.LOGIC -> LogicChecks.all()
                    QualitySuite.DATA -> LogicChecks.data(work)
                    QualitySuite.ENVIRONMENT -> EnvironmentChecks(app).all()
                    QualitySuite.ALL -> LogicChecks.all() + LogicChecks.data(work) + EnvironmentChecks(app).all()
                }
            }
        )
    }
}
