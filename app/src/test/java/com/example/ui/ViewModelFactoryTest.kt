package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * `by viewModels()` without a custom factory creates AndroidViewModels through a public
 * constructor taking exactly (Application), found by reflection at runtime. A Kotlin default
 * parameter does not produce that constructor, and the app crashed on launch because of it.
 * This checks every screen ViewModel on the JVM, without a device.
 */
class ViewModelFactoryTest {
    private val viewModels: List<Class<out AndroidViewModel>> = listOf(
        AppViewModel::class.java,
        TaskViewModel::class.java,
        TaskCrudViewModel::class.java,
        NotesViewModel::class.java,
        CalendarViewModel::class.java,
        SettingsViewModel::class.java,
        AssistantViewModel::class.java
    )

    @Test
    fun everyViewModelHasTheConstructorTheDefaultFactoryUses() {
        viewModels.forEach { vm ->
            assertNotNull("${vm.simpleName} needs a public (Application) constructor", vm.getConstructor(Application::class.java))
        }
    }
}
