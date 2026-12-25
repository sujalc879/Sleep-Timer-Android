package com.sujal.sleeptimer.feature.settings

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PrivacyPolicyTest {
    /** Google Play links to PRIVACY.md and requires the policy inside the app, so the two must say the same. */
    @Test fun thePublishedPolicyContainsEveryParagraphShownInTheApp() {
        val published = File("../../PRIVACY.md").readText()
        val shown = ApplicationProvider.getApplicationContext<Application>().resources
            .getStringArray(R.array.privacy_policy)

        assertThat(shown).isNotEmpty()
        shown.forEach { assertThat(published).contains(it) }
    }
}
