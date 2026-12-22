package com.chalkmate.core.domain.api

import javax.inject.Qualifier

/**
 * Qualifier marking an application-lifetime `CoroutineScope` owned by the app component (`C4`).
 *
 * Used for start-up and background maintenance work such as `OrphanDerivedDataCleaner` so no
 * module creates an unowned `CoroutineScope` or uses `GlobalScope`.
 */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope
