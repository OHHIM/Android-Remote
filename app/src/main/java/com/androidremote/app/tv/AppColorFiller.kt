package com.androidremote.app.tv

import com.androidremote.app.data.AppShortcut
import com.androidremote.app.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What looking up an app's icon colours found. */
sealed interface IconLookup {
    data class Found(val colors: AppColors) : IconLookup
    /** The app has no Play Store page (sideloaded), so its button keeps the default colours. */
    data object NotOnStore : IconLookup
    data class Failed(val reason: String) : IconLookup
}

/** Where icon colours come from (the Play Store in the app, a fake in tests). */
fun interface IconSource {
    suspend fun fetch(packageName: String): IconLookup
}

/** Progress of a colour lookup, shown under the app button in Settings. */
enum class ColorStatus { Loading, NotOnStore, Failed }

/**
 * Gives app buttons left on "From icon" (no background colour) their icon's colours. It runs for
 * the life of the app rather than the Settings screen, so leaving Settings doesn't cancel it.
 * Each app is looked up once; a failed lookup is tried again only through [retry].
 */
class AppColorFiller(
    private val scope: CoroutineScope,
    settings: Flow<Settings>,
    private val source: IconSource,
    private val save: ((Settings) -> Settings) -> Unit,
) {
    private val _status = MutableStateFlow<Map<String, ColorStatus>>(emptyMap())
    val status: StateFlow<Map<String, ColorStatus>> = _status.asStateFlow()

    private val found = HashMap<String, AppColors>()
    private val jobs = HashMap<String, Job>()

    init {
        scope.launch {
            settings.map(::needingColors).distinctUntilChanged().collect { packages -> packages.forEach(::request) }
        }
    }

    /** Look [packageName] up again, e.g. after "From icon" is chosen or a lookup failed. */
    fun retry(packageName: String) {
        if (jobs[packageName]?.isActive == true) return
        _status.update { it - packageName }
        request(packageName)
    }

    private fun request(packageName: String) {
        found[packageName]?.let { colors ->
            save { it.withIconColors(packageName, colors) }
            return
        }
        if (jobs[packageName]?.isActive == true || packageName in _status.value) return
        _status.update { it + (packageName to ColorStatus.Loading) }
        jobs[packageName] = scope.launch {
            when (val result = source.fetch(packageName)) {
                is IconLookup.Found -> {
                    found[packageName] = result.colors
                    _status.update { it - packageName }
                    save { it.withIconColors(packageName, result.colors) }
                }
                IconLookup.NotOnStore -> _status.update { it + (packageName to ColorStatus.NotOnStore) }
                is IconLookup.Failed -> _status.update { it + (packageName to ColorStatus.Failed) }
            }
        }
    }
}

/** Apps on the buttons that still need colours from their icon. */
fun needingColors(settings: Settings): List<String> =
    listOfNotNull(settings.leftApp, settings.rightApp).filter { it.background == null }.map { it.packageName }.distinct()

/**
 * [colors] applied to every button showing [packageName] that is still on "From icon". A text
 * colour the user chose is kept. Buttons that changed app or got a colour meanwhile are untouched.
 */
fun Settings.withIconColors(packageName: String, colors: AppColors): Settings {
    fun AppShortcut?.fill() =
        if (this != null && this.packageName == packageName && background == null) {
            copy(background = colors.background, text = text ?: colors.text)
        } else {
            this
        }
    return copy(leftApp = leftApp.fill(), rightApp = rightApp.fill())
}
