package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("RewardBD", appName)
  }

  @Test
  fun `verify seeded users and database initialization`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = AppDatabase.getInstance(context)
    AppDatabase.seedInitialData(db)

    val admin = db.userDao().getUserById("admin_001")
    assertNotNull(admin)
    assertEquals("admin@rewardbd.com", admin?.email)

    val user = db.userDao().getUserById("user_demo_101")
    assertNotNull(user)
    assertEquals("user@example.com", user?.email)
  }
}

