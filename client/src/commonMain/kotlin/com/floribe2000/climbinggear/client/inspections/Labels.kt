package com.floribe2000.climbinggear.client.inspections

import androidx.compose.runtime.Composable
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inspections_outcome_fail
import com.floribe2000.climbinggear.client.resources.inspections_outcome_pass
import com.floribe2000.climbinggear.client.resources.inspections_outcome_pass_with_wear
import com.floribe2000.climbinggear.client.resources.inspections_outcome_retire
import com.floribe2000.climbinggear.client.resources.inspections_outcome_unknown
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun outcomeLabel(outcome: InspectionOutcome): String =
    stringResource(
        when (outcome) {
            InspectionOutcome.PASS -> Res.string.inspections_outcome_pass
            InspectionOutcome.PASS_WITH_WEAR -> Res.string.inspections_outcome_pass_with_wear
            InspectionOutcome.FAIL -> Res.string.inspections_outcome_fail
            InspectionOutcome.RETIRE -> Res.string.inspections_outcome_retire
            InspectionOutcome.UNKNOWN -> Res.string.inspections_outcome_unknown
        },
    )

/** Whether the item must not be used any longer. */
internal val InspectionOutcome.isBad get() = this == InspectionOutcome.FAIL || this == InspectionOutcome.RETIRE
