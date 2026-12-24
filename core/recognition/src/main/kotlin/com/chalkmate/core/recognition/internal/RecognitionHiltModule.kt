package com.chalkmate.core.recognition.internal

import com.chalkmate.core.domain.api.HandwritingModelManager
import com.chalkmate.core.domain.api.StrokeRecognizer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RecognitionHiltModule {
    @Binds
    @Singleton
    abstract fun bindHandwritingModelManager(impl: MlKitHandwritingModelManager): HandwritingModelManager

    @Binds
    @Singleton
    abstract fun bindStrokeRecognizer(impl: MlKitStrokeRecognizer): StrokeRecognizer
}
