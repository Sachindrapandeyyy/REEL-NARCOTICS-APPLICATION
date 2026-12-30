package com.zenith.focus.core.update

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class UpdateManager(
    private val context: Context,
    private val repository: UpdateRepository = UpdateRepositoryImpl(context),
    private val downloader: UpdateDownloader = UpdateDownloader(context),
    private val verifier: UpdateVerifier = UpdateVerifier(context),
    private val installer: UpdateInstaller = UpdateInstaller(context),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var installing: UpdateState.ReadyToInstall? = null
    private var lastAttempt = 0L

    // Returning from Android settings must preserve a verified download. A cancelled
    // installer returns to the Install button without downloading the APK again.
    fun onForeground() {
        if (_state.value is UpdateState.Installing) {
            _state.value = installing ?: UpdateState.Idle
            installing = null
            return
        }
        if (!AutoUpdatePolicy.canCheck(_state.value) || activeJob?.isActive == true) return
        checkForUpdates(automatic = true)
    }

    val currentVersionCode: Int by lazy {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        } catch (e: Exception) {
            com.zenith.focus.BuildConfig.VERSION_CODE
        }
    }

    val currentVersionName: String by lazy {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: com.zenith.focus.BuildConfig.VERSION_NAME
        } catch (e: Exception) {
            com.zenith.focus.BuildConfig.VERSION_NAME
        }
    }

    private val checker = UpdateChecker(
        expectedPackageName = context.packageName,
        currentVersionCode = currentVersionCode,
        currentVersionName = currentVersionName
    )

    fun checkForUpdates(manifestUrl: String = UpdateConfig.DEFAULT_MANIFEST_URL, automatic: Boolean = false) {
        if (_state.value is UpdateState.Checking ||
            _state.value is UpdateState.Downloading ||
            _state.value is UpdateState.Verifying ||
            _state.value is UpdateState.ReadyToInstall ||
            _state.value is UpdateState.Installing
        ) {
            return
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            if (automatic) {
                val lastSuccess = repository.getLastCheckedTime()
                coroutineContext.ensureActive()
                if (!AutoUpdatePolicy.canCheck(_state.value) ||
                    !AutoUpdatePolicy.isDue(System.currentTimeMillis(), lastSuccess, lastAttempt)) return@launch
            }
            lastAttempt = System.currentTimeMillis()
            _state.value = UpdateState.Checking
            val result = repository.fetchLatestManifest(manifestUrl)

            coroutineContext.ensureActive()
            val failure = result.exceptionOrNull()
            if (failure is CancellationException) throw failure
            result.fold(
                onSuccess = { manifest ->
                    when (val check = checker.evaluate(manifest)) {
                        is CheckResult.UpdateAvailable -> {
                            _state.value = UpdateState.Available(
                                manifest = check.manifest,
                                isMandatory = check.isMandatory
                            )
                        }
                        is CheckResult.UpToDate -> {
                            _state.value = UpdateState.UpToDate(
                                currentVersionCode = check.currentVersionCode,
                                currentVersionName = check.currentVersionName
                            )
                        }
                        is CheckResult.Error -> {
                            _state.value = if (automatic) UpdateState.Idle else UpdateState.Failed(check.exception)
                        }
                    }
                },
                onFailure = { error ->
                    val updateEx = (error as? UpdateException)
                        ?: UpdateException.NetworkException(error.localizedMessage ?: "Network error", error)
                    _state.value = if (automatic) UpdateState.Idle else UpdateState.Failed(updateEx)
                }
            )
            if (_state.value is UpdateState.UpToDate || _state.value is UpdateState.Available) {
                repository.saveLastCheckedTime(System.currentTimeMillis())
            }
        }
    }

    fun startDownload(manifest: UpdateManifest) {
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.Verifying) return

        activeJob?.cancel()
        activeJob = scope.launch {
            _state.value = UpdateState.Downloading(0, 0, manifest.apk.sizeBytes)

            try {
                var downloadedFile: File? = null

                downloader.download(manifest).collect { progress ->
                    if (progress.completedFile != null) {
                        downloadedFile = progress.completedFile
                    } else {
                        _state.value = UpdateState.Downloading(
                            progressPercent = progress.percent,
                            bytesDownloaded = progress.bytesDownloaded,
                            totalBytes = progress.totalBytes
                        )
                    }
                }

                val finalFile = downloadedFile
                if (finalFile == null || !finalFile.exists()) {
                    throw UpdateException.NetworkException("Downloaded file not found on disk")
                }

                // Verification step (run SHA-256 & archive parsing off Main thread to avoid ANR)
                _state.value = UpdateState.Verifying
                val verifyResult = withContext(Dispatchers.IO) {
                    verifier.verify(finalFile, manifest)
                }

                verifyResult.fold(
                    onSuccess = {
                        _state.value = UpdateState.ReadyToInstall(finalFile, manifest)
                    },
                    onFailure = { ex ->
                        val err = (ex as? UpdateException)
                            ?: UpdateException.SecurityVerificationException(ex.localizedMessage ?: "Verification failed")
                        _state.value = UpdateState.Failed(err)
                    }
                )

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? UpdateException)
                    ?: UpdateException.NetworkException("Download failed: ${e.localizedMessage}", e)
                _state.value = UpdateState.Failed(err)
            }
        }
    }

    fun installUpdate(apkFile: File) {
        val ready = _state.value as? UpdateState.ReadyToInstall ?: return
        if (ready.apkFile != apkFile) return
        installing = ready
        _state.value = UpdateState.Installing
        val result = installer.install(apkFile)
        result.onFailure { ex ->
            installing = null
            val err = (ex as? UpdateException)
                ?: UpdateException.InstallationException(ex.localizedMessage ?: "Installation failed", ex)
            _state.value = UpdateState.Failed(err)
        }
    }

    fun resetState() {
        installing = null
        activeJob?.cancel()
        _state.value = UpdateState.Idle
    }

    fun canRequestPackageInstalls(): Boolean = installer.canRequestPackageInstalls()
    fun getManageUnknownAppSourcesIntent() = installer.getManageUnknownAppSourcesIntent()
}
