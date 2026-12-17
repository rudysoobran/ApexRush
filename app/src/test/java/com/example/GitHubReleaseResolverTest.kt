package com.example

import com.example.data.remote.GitHubReleaseResolver
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseResolverTest {

    @Test
    fun parsesOwnerAndRepoFromShorthandAndUrl() {
        assertEquals("octocat" to "apex-rush", GitHubReleaseResolver.parseOwnerAndRepo("octocat/apex-rush"))
        assertEquals("octocat" to "apex-rush", GitHubReleaseResolver.parseOwnerAndRepo("https://github.com/octocat/apex-rush"))
        assertEquals("octocat" to "apex-rush", GitHubReleaseResolver.parseOwnerAndRepo("https://github.com/octocat/apex-rush/releases"))
        assertNull(GitHubReleaseResolver.parseOwnerAndRepo("https://github.com/octocat/apex-rush/releases/download/v1.0/app-release.apk"))
        assertNull(GitHubReleaseResolver.parseOwnerAndRepo("invalid"))
    }

    @Test
    fun zxingEncodesGithubReleaseApkUrlToQrMatrix() {
        val matrix = QRCodeWriter().encode(
            "https://github.com/example/apex-rush/releases/latest",
            BarcodeFormat.QR_CODE,
            0,
            0
        )
        assertTrue(matrix.width >= 21)
        assertEquals(matrix.width, matrix.height)
    }
}
