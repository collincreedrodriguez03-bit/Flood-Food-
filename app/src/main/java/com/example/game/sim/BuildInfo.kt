package com.example.game.sim

import com.example.BuildConfig

/**
 * Single authoritative build identity derived directly from Gradle's
 * generated BuildConfig (app/build.gradle.kts versionName / versionCode).
 */
object BuildInfo {
    val versionName: String get() = BuildConfig.VERSION_NAME
    val versionCode: Int get() = BuildConfig.VERSION_CODE
    val displayVersion: String get() = "Build $versionName"
    val badgeVersion: String get() = "BUILD $versionName"
    val uppercaseVersion: String get() = displayVersion.uppercase()
}
