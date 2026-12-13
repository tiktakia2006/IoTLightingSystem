package ua.kpi.practical_example_27.di

import android.content.Context
import java.io.File
import ua.kpi.diagnostics.EnvironmentChecks
import ua.kpi.diagnostics.LogicChecks
import ua.kpi.practical_example_27.viewmodel.ReleaseViewModel
import ua.kpi.release.AndroidBuildReader

object Lab27Graph {
    fun release(context: Context): ReleaseViewModel {
        val app = context.applicationContext
        return ReleaseViewModel(
            snapshot = { AndroidBuildReader.read(app) },
            freeBytes = { app.filesDir.usableSpace },
            selfChecks = {
                val work = File(app.cacheDir, "selfcheck").apply { mkdirs() }
                LogicChecks.all() + LogicChecks.data(work) + EnvironmentChecks(app).all()
            }
        )
    }
}
