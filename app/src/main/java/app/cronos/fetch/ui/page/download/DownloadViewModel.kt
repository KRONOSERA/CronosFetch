@file:OptIn(ExperimentalMaterial3Api::class)

package app.cronos.fetch.ui.page.download

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cronos.fetch.App.Companion.context
import app.cronos.fetch.Downloader
import app.cronos.fetch.Downloader.State
import app.cronos.fetch.Downloader.manageDownloadError
import app.cronos.fetch.Downloader.updatePlaylistResult
import app.cronos.fetch.R
import app.cronos.fetch.util.CUSTOM_COMMAND
import app.cronos.fetch.util.DownloadUtil
import app.cronos.fetch.util.DownloadPolicy
import app.cronos.fetch.util.FORMAT_SELECTION
import app.cronos.fetch.util.PLAYLIST
import app.cronos.fetch.util.PlaylistResult
import app.cronos.fetch.util.PreferenceUtil.getBoolean
import app.cronos.fetch.util.ToastUtil
import app.cronos.fetch.util.VideoInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
@OptIn(ExperimentalMaterial3Api::class)

// TODO: Refactoring for introducing multitasking and download queue management
class DownloadViewModel @Inject constructor() : ViewModel() {


    private val mutableViewStateFlow = MutableStateFlow(ViewState())
    val viewStateFlow = mutableViewStateFlow.asStateFlow()

    val videoInfoFlow = MutableStateFlow(VideoInfo())

    data class ViewState(
        val showPlaylistSelectionDialog: Boolean = false,
        val url: String = "",
        val showFormatSelectionPage: Boolean = false,
        val isUrlSharingTriggered: Boolean = false,
    )

    fun updateUrl(url: String, isUrlSharingTriggered: Boolean = false) =
        mutableViewStateFlow.update {
            it.copy(
                url = url, isUrlSharingTriggered = isUrlSharingTriggered
            )
        }

    fun startDownloadVideo() {
        val url = viewStateFlow.value.url
        Downloader.clearErrorState()
        if (CUSTOM_COMMAND.getBoolean()) {
            DownloadUtil.reportCommandsDisabled()
            return
        }
        if (!Downloader.isDownloaderAvailable())
            return
        if (url.isBlank()) {
            ToastUtil.makeToast(context.getString(R.string.url_empty))
            return
        }
        if (!DownloadPolicy.accepts(url)) {
            ToastUtil.makeToast(context.getString(R.string.unsupported_download_url))
            return
        }
        if (android.os.Build.VERSION.SDK_INT < 29 &&
            app.cronos.fetch.util.ScopedSettings.tree(context, false).isEmpty() &&
            app.cronos.fetch.util.ScopedSettings.tree(context, true).isEmpty()
        ) {
            ToastUtil.makeToast(context.getString(R.string.choose_download_folder))
            return
        }
        if (PLAYLIST.getBoolean()) {
            viewModelScope.launch(Dispatchers.IO) { parsePlaylistInfo(url) }
            return
        }

        if (FORMAT_SELECTION.getBoolean()) {
            viewModelScope.launch(Dispatchers.IO) { fetchInfoForFormatSelection(url) }
            return
        }

        Downloader.getInfoAndDownload(url)
    }


    private fun fetchInfoForFormatSelection(url: String) {
        val ticket = app.cronos.fetch.util.CancellationEpoch.snapshot()
        Downloader.updateState(State.FetchingInfo)
        DownloadUtil.fetchVideoInfoFromUrl(url = url).onSuccess {
            app.cronos.fetch.util.CancellationEpoch.check(ticket)
            showFormatSelectionPageOrDownload(it)
        }.onFailure {
            manageDownloadError(th = it, isFetchingInfo = true, isTaskAborted = true)
        }
        if (app.cronos.fetch.util.CancellationEpoch.isCurrent(ticket)) Downloader.updateState(State.Idle)
    }


    private fun parsePlaylistInfo(url: String): Unit =
        Downloader.run {
            val ticket = app.cronos.fetch.util.CancellationEpoch.snapshot()
            if (!isDownloaderAvailable()) return
            clearErrorState()
            updateState(State.FetchingInfo)
            DownloadUtil.getPlaylistOrVideoInfo(url).onSuccess { info ->
                app.cronos.fetch.util.CancellationEpoch.check(ticket)
                updateState(State.Idle)
                when (info) {
                    is PlaylistResult -> {
                        showPlaylistPage(info)
                    }

                    is VideoInfo -> {
                        if (FORMAT_SELECTION.getBoolean()) {

                            showFormatSelectionPageOrDownload(info)
                        } else if (isDownloaderAvailable()) {
                            downloadVideoWithInfo(info = info)
                        }
                    }
                }
            }.onFailure {
                manageDownloadError(
                    th = it,
                    isFetchingInfo = true,
                    isTaskAborted = true
                )
            }
        }

    private fun showPlaylistPage(playlistResult: PlaylistResult) {
        updatePlaylistResult(playlistResult)
        mutableViewStateFlow.update {
            it.copy(
                showPlaylistSelectionDialog = true,
            )
        }
    }

    private fun showFormatSelectionPageOrDownload(info: VideoInfo) {
        if (info.format.isNullOrEmpty())
            Downloader.downloadVideoWithInfo(info)
        else {
            videoInfoFlow.update { info }
            mutableViewStateFlow.update {
                it.copy(
                    showFormatSelectionPage = true,
                )
            }
        }
    }

    fun hidePlaylistDialog() {
        mutableViewStateFlow.update { it.copy(showPlaylistSelectionDialog = false) }
    }

    fun hideFormatPage() {
        mutableViewStateFlow.update { it.copy(showFormatSelectionPage = false) }
    }

    fun onShareIntentConsumed() {
        mutableViewStateFlow.update { it.copy(isUrlSharingTriggered = false) }
    }

    companion object {
        private const val TAG = "DownloadViewModel"
    }
}