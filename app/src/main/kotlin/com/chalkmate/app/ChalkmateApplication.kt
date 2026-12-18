package com.chalkmate.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Root of the Hilt graph. Implementations of core:domain interfaces are bound from here down. */
@HiltAndroidApp
class ChalkmateApplication : Application()
