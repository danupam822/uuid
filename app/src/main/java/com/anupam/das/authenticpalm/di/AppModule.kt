package com.anupam.das.authenticpalm.di


import android.content.Context
import com.anupam.das.authenticpalm.data.local.FileStorageHelper
import com.anupam.das.authenticpalm.data.repo.CameraAnalysisRepository
import com.anupam.das.authenticpalm.data.repo.DetectionRepository
import com.anupam.das.authenticpalm.data.repo.StorageRepository

import com.anupam.das.authenticpalm.utils.BlurDetectionHelper
import com.anupam.das.authenticpalm.utils.CameraHelper
import com.anupam.das.authenticpalm.utils.MinutiaeHelper
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideBlurDetectionHelper(): BlurDetectionHelper =
        BlurDetectionHelper()

    @Provides
    @Singleton
    fun provideMinutiaeHelper(): MinutiaeHelper =
        MinutiaeHelper()

    @Provides
    @Singleton
    fun provideCameraHelper(
        blurDetectionHelper: BlurDetectionHelper
    ): CameraHelper = CameraHelper(blurDetectionHelper)

    @Provides
    @Singleton
    fun provideFileStorageHelper(
        @ApplicationContext context: Context
    ): FileStorageHelper = FileStorageHelper(context)

    @Provides
    @Singleton
    fun provideStorageRepository(
        fileStorageHelper: FileStorageHelper
    ): StorageRepository = StorageRepository(fileStorageHelper)

    @Provides
    @Singleton
    fun provideCameraAnalysisRepository(): CameraAnalysisRepository =
        CameraAnalysisRepository()

    @Provides
    @Singleton
    fun provideDetectionRepository(
        minutiaeHelper: MinutiaeHelper
    ): DetectionRepository = DetectionRepository(minutiaeHelper)
}