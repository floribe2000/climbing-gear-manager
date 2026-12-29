package com.floribe2000.climbinggear.android

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun aNewUserSeesTheLogin() {
        compose.waitUntilAtLeastOneExists(hasText("Sign in"), timeoutMillis = 10_000)
        compose.onNodeWithText("Sign in").assertIsDisplayed()
    }

    @Test
    fun rotatingTheScreenDoesNotEndTheApp() {
        compose.activityRule.scenario.recreate()
        compose.waitUntilAtLeastOneExists(hasText("Sign in"), timeoutMillis = 10_000)
    }
}
