package com.floribe2000.climbinggear.client.inventory.api

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.SignalColor
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.core.ui.markSelected
import com.floribe2000.climbinggear.client.core.ui.rowColors
import com.floribe2000.climbinggear.client.core.ui.signalColors
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_at_latest
import com.floribe2000.climbinggear.client.resources.inventory_next_check_row
import com.floribe2000.climbinggear.client.resources.inventory_not_checked
import com.floribe2000.climbinggear.client.resources.inventory_replace_part_row
import com.floribe2000.climbinggear.client.resources.inventory_retire_by_row
import com.floribe2000.climbinggear.client.resources.inventory_status_check_due_soon
import com.floribe2000.climbinggear.client.resources.inventory_status_check_overdue
import com.floribe2000.climbinggear.client.resources.inventory_status_do_not_use
import com.floribe2000.climbinggear.client.resources.inventory_status_missing_data
import com.floribe2000.climbinggear.client.resources.inventory_status_ok
import com.floribe2000.climbinggear.client.resources.inventory_status_retire_due
import com.floribe2000.climbinggear.client.resources.inventory_status_retire_due_soon
import com.floribe2000.climbinggear.client.resources.inventory_status_retired
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Composable
fun statusLabel(status: DerivedStatus): String =
    stringResource(
        when (status) {
            DerivedStatus.OK -> Res.string.inventory_status_ok
            DerivedStatus.CHECK_DUE_SOON -> Res.string.inventory_status_check_due_soon
            DerivedStatus.CHECK_OVERDUE -> Res.string.inventory_status_check_overdue
            DerivedStatus.RETIRE_DUE_SOON -> Res.string.inventory_status_retire_due_soon
            DerivedStatus.RETIRE_DUE -> Res.string.inventory_status_retire_due
            DerivedStatus.DO_NOT_USE -> Res.string.inventory_status_do_not_use
            DerivedStatus.RETIRED -> Res.string.inventory_status_retired
            DerivedStatus.MISSING_DATA -> Res.string.inventory_status_missing_data
        },
    )

@Composable
fun statusColor(status: DerivedStatus): SignalColor =
    with(MaterialTheme.signalColors) {
        when (status) {
            DerivedStatus.OK -> fine
            DerivedStatus.CHECK_DUE_SOON, DerivedStatus.RETIRE_DUE_SOON, DerivedStatus.MISSING_DATA -> soon
            DerivedStatus.CHECK_OVERDUE, DerivedStatus.RETIRE_DUE, DerivedStatus.DO_NOT_USE -> urgent
            DerivedStatus.RETIRED -> neutral
        }
    }

@Composable
fun StatusChip(status: DerivedStatus) {
    val color = statusColor(status)
    Surface(color = color.container, contentColor = color.content, shape = MaterialTheme.shapes.small) {
        Text(
            statusLabel(status),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

private val retireStatuses = setOf(DerivedStatus.RETIRE_DUE, DerivedStatus.RETIRE_DUE_SOON)

/**
 * One item in a list. The [modifier] says what happens when it is touched.
 *
 * @param isSelected its details are visible next to the list
 */
@Composable
fun ItemRow(
    row: ItemWithStatus,
    modifier: Modifier,
    isSelected: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    ListItem(
        overlineContent = {
            Text(row.item.tagId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        },
        supportingContent = {
            Text(rowDates(row).ifEmpty { listOf(categoryLabel(row.item.category)) }.joinToString("\n"))
        },
        leadingContent = leadingContent,
        trailingContent = { StatusChips(row.shownStatuses) },
        modifier = modifier.markSelected(isSelected),
        colors = rowColors(isSelected),
    ) {
        Text(itemTitle(row.item))
    }
}

/** What has to be done until when. A check that comes before the item has to be replaced must not be hidden. */
@Composable
private fun rowDates(row: ItemWithStatus): List<String> {
    val retireBy = row.retireBy.takeIf { row.status in retireStatuses }
    val nextCheck = row.nextCheck.takeIf { it == null || retireBy == null || it < retireBy }
    return listOfNotNull(
        retireBy?.let {
            val date = dateLabel(it, row.isRetireByCertain)
            row.partToReplace?.let { part -> stringResource(Res.string.inventory_replace_part_row, part.name, date) }
                ?: stringResource(Res.string.inventory_retire_by_row, date)
        },
        when {
            nextCheck != null -> {
                stringResource(Res.string.inventory_next_check_row, dateLabel(nextCheck, row.isNextCheckCertain))
            }

            retireBy == null && row.item.lastInspectionDate == null -> {
                stringResource(Res.string.inventory_not_checked)
            }

            else -> {
                null
            }
        },
    )
}

/** @param isCertain false if the date could be earlier, because something is not known */
@Composable
internal fun dateLabel(
    date: LocalDate,
    isCertain: Boolean,
): String = formatDate(date).let { if (isCertain) it else stringResource(Res.string.inventory_at_latest, it) }

@Composable
fun StatusChips(statuses: Set<DerivedStatus>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
        statuses.forEach { StatusChip(it) }
    }
}
