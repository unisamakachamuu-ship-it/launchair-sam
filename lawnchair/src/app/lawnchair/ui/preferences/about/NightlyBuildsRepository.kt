package app.lawnchair.ui.preferences.about

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import app.lawnchair.util.getApkVersionComparison
import com.android.launcher3.BuildConfig
import com.android.launcher3.Utilities
import java.io.File
import java.io.IOException
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.outputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.create

class NightlyBuildsRepository(
    val applicationContext: Context,
    val api: GitHubService,
) {
    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val updateState: StateFlow<UpdateState>
        field = MutableStateFlow<UpdateState>(UpdateState.UpToDate)

    private var currentBuildNumber: Int = 0
    private var latestBuildNumber: Int = 0
    private var currentCommitHash: String = BuildConfig.COMMIT_HASH
    private var lastAutoCheckTimeMs: Long = 0L

    val isSamBuild: Boolean
        get() = BuildConfig.APPLICATION_ID.contains("sam")

    fun checkForUpdateIfStale(autoDownloadIfAvailable: Boolean = false) {
        val state = updateState.value
        if (state is UpdateState.Checking ||
            state is UpdateState.Downloading ||
            state is UpdateState.Downloaded
        ) {
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastAutoCheckTimeMs < AUTO_CHECK_COOLDOWN_MS) {
            return
        }
        lastAutoCheckTimeMs = now
        checkForUpdate(autoDownloadIfAvailable = autoDownloadIfAvailable)
    }

    fun checkForUpdate(autoDownloadIfAvailable: Boolean = false) {
        if (updateState.value is UpdateState.Downloading) return
        coroutineScope.launch(Dispatchers.Default) {
            updateState.update { UpdateState.Checking }
            try {
                if (isSamBuild) {
                    checkSamUpdate(autoDownloadIfAvailable)
                } else {
                    checkNightlyUpdate()
                }
            } catch (e: Exception) {
                when (e) {
                    is IOException -> {
                        Log.e(TAG, "Network error during update check", e)
                    }

                    else -> {
                        Log.e(TAG, "Failed to check for update", e)
                    }
                }
                updateState.update { UpdateState.Failed }
            }
        }
    }

    private suspend fun checkSamUpdate(autoDownloadIfAvailable: Boolean) {
        val releases = api.getRepositoryReleases(SAM_REPO_OWNER, SAM_REPO_NAME)
        val release = releases.firstOrNull { it.tagName == SAM_RELEASE_TAG }
            ?: releases.firstOrNull()

        val preferredAssetName = if (BuildConfig.DEBUG) {
            "launchair-sam-debug.apk"
        } else {
            "launchair-sam-release.apk"
        }
        val asset = release?.assets?.firstOrNull { it.name.equals(preferredAssetName, ignoreCase = true) }
            ?: release?.assets?.firstOrNull {
                val lower = it.name.lowercase()
                lower.endsWith(".apk") && (if (BuildConfig.DEBUG) lower.contains("debug") else lower.contains("release"))
            }
            ?: release?.assets?.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }

        currentBuildNumber = parseBuildNumber(BuildConfig.VERSION_DISPLAY_NAME)
        latestBuildNumber = parseBuildNumber(release?.name)
            .takeIf { it > 0 }
            ?: parseBodyBuildNumber(release?.body)
        val latestCommit = parseBodyCommit(release?.body)

        val isNewerByBuild = latestBuildNumber > 0 && latestBuildNumber > currentBuildNumber
        val isNewerByCommit = !latestCommit.isNullOrBlank() &&
            currentCommitHash.isNotBlank() &&
            !latestCommit.startsWith(currentCommitHash, ignoreCase = true) &&
            !currentCommitHash.startsWith(latestCommit, ignoreCase = true)

        if (asset != null && (isNewerByBuild || isNewerByCommit)) {
            val commitList = getCommitsSinceCurrentVersion(
                owner = SAM_REPO_OWNER,
                repo = SAM_REPO_NAME,
                branch = SAM_BRANCH,
            )

            updateState.update {
                UpdateState.Available(
                    name = asset.name,
                    url = asset.browserDownloadUrl,
                    changelogState = if (commitList != null) {
                        ChangelogState(
                            commits = commitList,
                            currentBuildNumber = currentBuildNumber,
                            latestBuildNumber = latestBuildNumber,
                        )
                    } else {
                        null
                    },
                    expectedSha256 = asset.sha256Hash,
                )
            }
            if (autoDownloadIfAvailable) {
                downloadUpdate(autoInstallWhenReady = false)
            }
        } else {
            updateState.update { UpdateState.UpToDate }
        }
    }

    private suspend fun checkNightlyUpdate() {
        val releases = api.getReleases()
        val nightly = releases.firstOrNull { it.tagName == "nightly" }
        val asset = nightly?.assets?.firstOrNull()

        val majorVersion = applicationContext.getApkVersionComparison().first[0]
        val expectedBranch = "$majorVersion-dev"

        if (nightly != null && nightly.targetCommitish != expectedBranch) {
            Log.d(TAG, "Skipping update from branch ${nightly.targetCommitish}, expected $expectedBranch")
            updateState.update { UpdateState.Disabled(UpdateDisabledReason.MAJOR_IS_NEWER) }
            return
        }

        currentBuildNumber = parseBuildNumber(BuildConfig.VERSION_DISPLAY_NAME)
        latestBuildNumber =
            asset?.name?.substringAfter("_")?.substringBefore("-")?.toIntOrNull() ?: 0

        if (asset != null && latestBuildNumber > currentBuildNumber) {
            val commitList = getCommitsSinceCurrentVersion(
                owner = "LawnchairLauncher",
                repo = "lawnchair",
                branch = expectedBranch,
            )

            updateState.update {
                UpdateState.Available(
                    asset.name,
                    asset.browserDownloadUrl,
                    changelogState = if (commitList != null) {
                        ChangelogState(
                            commits = commitList,
                            currentBuildNumber = currentBuildNumber,
                            latestBuildNumber = latestBuildNumber,
                        )
                    } else {
                        null
                    },
                    expectedSha256 = asset.sha256Hash,
                )
            }
        } else {
            updateState.update { UpdateState.UpToDate }
        }
    }

    fun downloadUpdate(autoInstallWhenReady: Boolean = false) {
        val currentState = updateState.value
        if (currentState !is UpdateState.Available) return

        coroutineScope.launch(Dispatchers.IO) {
            updateState.update { UpdateState.Downloading(0f) }
            try {
                val file = downloadApk(currentState.url, currentState.expectedSha256) { progress ->
                    updateState.update { UpdateState.Downloading(progress) }
                }
                if (file != null) {
                    updateState.update { UpdateState.Downloaded(file) }
                    if (autoInstallWhenReady && applicationContext.hasInstallPermission()) {
                        installUpdate(file)
                    }
                } else {
                    Log.e(TAG, "Downloaded file is null")
                    updateState.update { UpdateState.Failed }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Download failed", e)
                updateState.update { UpdateState.Failed }
            }
        }
    }

    fun installUpdate(file: File, forceInstall: Boolean = false) {
        if (!forceInstall && applicationContext.isApkMajorVersionNewer(file)) {
            updateState.update { UpdateState.MajorUpdate(file) }
            return
        }
        if (!applicationContext.hasInstallPermission()) {
            applicationContext.requestInstallPermission()
            return
        }
        val uri = FileProvider.getUriForFile(
            applicationContext,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        applicationContext.startActivity(intent)
    }

    fun resetToDownloaded(file: File) {
        updateState.update { UpdateState.Downloaded(file) }
    }

    private suspend fun getCommitsSinceCurrentVersion(
        owner: String,
        repo: String,
        branch: String,
    ): List<GitHubCommit>? {
        return try {
            val commits = api.getRepositoryCommits(owner, repo, branch)
            val currentIndex = commits.indexOfFirst { it.sha.startsWith(currentCommitHash) }

            if (currentIndex > 0) {
                commits.take(currentIndex)
            } else {
                commits.take(MAX_FALLBACK_COMMITS)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get commits", e)
            null
        }
    }

    private suspend fun downloadApk(url: String, expectedSha256: String?, onProgress: (Float) -> Unit): File? {
        return try {
            val cacheDir = applicationContext.cacheDir
            val apkDirPath = cacheDir.toPath().resolve("updates").createDirectories()
            val apkFilePath = apkDirPath.resolve("Lawnchair-update.apk").apply { deleteIfExists() }

            val responseBody = api.downloadFile(url)
            val totalBytes = responseBody.contentLength().toFloat()
            if (totalBytes <= 0) {
                Log.w(TAG, "Content length is invalid: $totalBytes")
                return null
            }

            val messageDigest = java.security.MessageDigest.getInstance("SHA-256")

            responseBody.byteStream().use { input ->
                apkFilePath.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var bytesDownloaded = 0L
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        messageDigest.update(buffer, 0, bytesRead)
                        bytesDownloaded += bytesRead
                        onProgress(bytesDownloaded / totalBytes)
                    }
                }
            }
            if (expectedSha256 != null) {
                val computedHash = messageDigest.digest().joinToString("") { "%02x".format(it) }
                if (!computedHash.equals(expectedSha256, ignoreCase = true)) {
                    Log.e(TAG, "SHA256 verification failed. Expected: $expectedSha256, Got: $computedHash")
                    apkFilePath.deleteIfExists()
                    return null
                }
                Log.d(TAG, "SHA256 verification passed: $computedHash")
            }

            apkFilePath.toFile()
        } catch (e: Exception) {
            Log.e(TAG, "APK download failed", e)
            null
        }
    }

    private fun parseBuildNumber(text: String?): Int {
        if (text.isNullOrBlank()) return 0
        val match = BUILD_NUMBER_REGEX.find(text) ?: return 0
        return match.groupValues[1].toIntOrNull() ?: 0
    }

    private fun parseBodyBuildNumber(body: String?): Int {
        if (body.isNullOrBlank()) return 0
        val match = BODY_BUILD_NUMBER_REGEX.find(body) ?: return 0
        return match.groupValues[1].toIntOrNull() ?: 0
    }

    private fun parseBodyCommit(body: String?): String? {
        if (body.isNullOrBlank()) return null
        return BODY_COMMIT_REGEX.find(body)?.groupValues?.getOrNull(1)
    }

    companion object {
        private const val TAG = "NightlyBuildsRepository"
        const val SAM_REPO_OWNER = "unisamakachamuu-ship-it"
        const val SAM_REPO_NAME = "launchair-sam"
        const val SAM_BRANCH = "main"
        const val SAM_RELEASE_TAG = "latest"
        const val SAM_RELEASES_URL = "https://github.com/$SAM_REPO_OWNER/$SAM_REPO_NAME/releases"
        private const val AUTO_CHECK_COOLDOWN_MS = 5 * 60 * 1000L

        private val BUILD_NUMBER_REGEX = Regex("#(\\d+)")
        private val BODY_BUILD_NUMBER_REGEX = Regex("build_number=(\\d+)")
        private val BODY_COMMIT_REGEX = Regex("commit=([0-9a-fA-F]{7,40})")

        @Volatile
        private var instance: NightlyBuildsRepository? = null

        fun getInstance(context: Context): NightlyBuildsRepository {
            return instance ?: synchronized(this) {
                instance ?: NightlyBuildsRepository(
                    applicationContext = context.applicationContext,
                    api = gitHubApiRetrofit.create(),
                ).also { instance = it }
            }
        }
    }
}

private fun Context.hasInstallPermission(): Boolean {
    return if (Utilities.ATLEAST_O) {
        packageManager.canRequestPackageInstalls()
    } else {
        true
    }
}

private fun Context.requestInstallPermission() {
    if (Utilities.ATLEAST_O) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:$packageName".toUri(),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }
}

/**
 * Checks if the downloaded APK file has a higher Major (AA) version than the currently
 * installed build.
 */
private fun Context.isApkMajorVersionNewer(apkFile: File): Boolean {
    val (currentParsed, apkParsed) = getApkVersionComparison(apkFile) ?: return false

    val apkMajor = apkParsed[0]
    val currentMajor = currentParsed[0]

    Log.d("UpdateCheck", "Current Major: $currentMajor, APK Major: $apkMajor")

    return apkMajor > currentMajor
}

private const val MAX_FALLBACK_COMMITS = 30
