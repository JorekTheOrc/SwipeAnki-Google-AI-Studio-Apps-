package com.example.di

import android.content.Context
import com.example.data.SwipeAnkiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesDataStore

class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.getInstance(context)
    val preferencesDataStore: UserPreferencesDataStore = UserPreferencesDataStore(context)
    val repository: SwipeAnkiRepository = SwipeAnkiRepository(
        folderDao = database.folderDao(),
        deckDao = database.deckDao(),
        cardDao = database.cardDao(),
        presetDao = database.promptPresetDao(),
        activityDao = database.activityDao(),
        preferencesDataStore = preferencesDataStore
    )
    val appContext: Context = context.applicationContext
}
