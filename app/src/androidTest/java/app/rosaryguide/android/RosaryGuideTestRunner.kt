package app.rosaryguide.android

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

/** Runs instrumented tests under the Hilt test application with fake Auth/Firestore. */
class RosaryGuideTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, name: String?, context: Context?): Application {
        return super.newApplication(cl, RosaryGuideTestApplication_Application::class.java.name, context)
    }
}
