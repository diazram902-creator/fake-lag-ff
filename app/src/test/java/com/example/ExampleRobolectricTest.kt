package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun readAppNameFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Fake Lag Pro", appName)
    }

    @Test
    fun invalidAndValidLicenseKey_updatesViewModelState() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app)

        vm.submitActivationKey("WRONG_KEY")
        assertEquals("KEY INVÁLIDA", vm.keyErrorMessage.value)

        vm.submitActivationKey("SPARTAN10K")
        assertNull(vm.keyErrorMessage.value)
        assertEquals(true, vm.unlockSuccessAnimating.value)
    }
}
