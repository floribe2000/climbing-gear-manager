package com.floribe2000.climbinggear.client.gearconfig.api

import androidx.compose.ui.text.intl.Locale
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import kotlinx.coroutines.flow.Flow

interface QuestionQueries {
    /** All questions in the order chosen by the admins, including archived ones, which are not asked any more. */
    fun questions(): Flow<List<ChecklistQuestion>>
}

/** The text in the language of the app. */
val LocalizedText.localized: String get() = forLanguage(Locale.current.language)
