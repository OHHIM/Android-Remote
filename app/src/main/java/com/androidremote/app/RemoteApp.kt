package com.androidremote.app

import android.app.Application
import android.content.Context

class RemoteApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

/** The process-wide [RemoteController], for activities, services, tiles and widgets alike. */
val Context.remoteController: RemoteController
    get() = (applicationContext as RemoteApp).container.controller

/** The process-wide [com.androidremote.app.update.Updater]. */
val Context.updater: com.androidremote.app.update.Updater
    get() = (applicationContext as RemoteApp).container.updater

/** The process-wide [com.androidremote.app.live.LiveSession]. */
val Context.liveSession: com.androidremote.app.live.LiveSession
    get() = (applicationContext as RemoteApp).container.live

/** The process-wide [TvSettingsOpener] (the gear button). */
val Context.tvSettings: TvSettingsOpener
    get() = (applicationContext as RemoteApp).container.tvSettings

/** The process-wide [com.androidremote.app.tv.TvApps] (the TCL skin's app list). */
val Context.tvApps: com.androidremote.app.tv.TvApps
    get() = (applicationContext as RemoteApp).container.tvApps

/** The process-wide [com.androidremote.app.tv.AppColorFiller] (TCL skin app button colours). */
val Context.appColors: com.androidremote.app.tv.AppColorFiller
    get() = (applicationContext as RemoteApp).container.appColors

/** The process-wide [TvAppLauncher] (TCL skin app buttons). */
val Context.tvAppLauncher: TvAppLauncher
    get() = (applicationContext as RemoteApp).container.tvAppLauncher

/** The process-wide [TvTyper] (TCL skin keyboard key). */
val Context.tvTyper: TvTyper
    get() = (applicationContext as RemoteApp).container.tvTyper

/** The process-wide [SleepTimer] (TCL skin sleep key). */
val Context.sleepTimer: SleepTimer
    get() = (applicationContext as RemoteApp).container.sleepTimer
