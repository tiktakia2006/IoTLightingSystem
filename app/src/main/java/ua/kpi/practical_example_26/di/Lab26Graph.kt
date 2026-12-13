package ua.kpi.practical_example_26.di

import android.content.Context
import ua.kpi.practical_example_26.viewmodel.ResourceViewModel
import ua.kpi.resources.AndroidResourceSource

object Lab26Graph {
    fun resources(context: Context): ResourceViewModel {
        val app = context.applicationContext
        return ResourceViewModel(realSource = { AndroidResourceSource(app) })
    }
}
