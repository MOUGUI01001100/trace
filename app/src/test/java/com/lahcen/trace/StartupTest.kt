package com.lahcen.trace

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Opens Trace the way a tap on its icon does; fails with the crash's stack trace if start-up breaks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartupTest {
    @Test fun opens() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        c.pause().stop().destroy()
    }

    @Test fun opensInArabic() {
        java.util.Locale.setDefault(java.util.Locale("ar"))
        try { Robolectric.buildActivity(MainActivity::class.java).setup() } finally { java.util.Locale.setDefault(java.util.Locale.ENGLISH) }
    }
}
