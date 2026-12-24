package com.acp.snakemath.testutil

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import com.acp.snakemath.app.MainActivity

/**
 * A real recreation that comes back with [content] instead of the app's own, so a test's fakes and the saved
 * navigation both survive it. Needs API 29.
 */
fun ActivityScenario<MainActivity>.recreateWith(content: ComponentActivity.() -> Unit) {
    lateinit var application: Application
    onActivity { application = it.application }
    val callbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
            (activity as? MainActivity)?.content()
        }
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
    application.registerActivityLifecycleCallbacks(callbacks)
    try {
        recreate()
    } finally {
        application.unregisterActivityLifecycleCallbacks(callbacks)
    }
}
