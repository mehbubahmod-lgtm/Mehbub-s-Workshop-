package com.example.drivesync.data.remote

object DriveScopes {
    const val DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
}

/**
 * Provides valid OAuth 2.0 Bearer access tokens scoped to [DriveScopes.DRIVE_FILE].
 *
 * Implementations can wrap Google Identity Services (`AuthorizationClient`) or `GoogleAuthUtil.getToken`.
 */
interface TokenProvider {
    suspend fun getAccessToken(): String

    /**
     * Called when Drive REST API returns HTTP 401.
     * Return a refreshed access token, or null if re-authentication is required.
     */
    suspend fun refreshAccessToken(): String? = null
}
