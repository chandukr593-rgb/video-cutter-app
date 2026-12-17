package com.videocutter.app

object AppConfig {
    const val GITHUB_USER = "YOUR_GITHUB_USERNAME"
    const val GITHUB_REPO = "video-cutter-app"
    const val GITHUB_BRANCH = "main"

    fun isConfigured(): Boolean {
        return GITHUB_USER.isNotBlank() &&
            GITHUB_USER != "YOUR_GITHUB_USERNAME" &&
            GITHUB_REPO.isNotBlank()
    }

    fun getVersionJsonUrl(): String {
        return "https://raw.githubusercontent.com/$GITHUB_USER/$GITHUB_REPO/$GITHUB_BRANCH/version.json"
    }
}
