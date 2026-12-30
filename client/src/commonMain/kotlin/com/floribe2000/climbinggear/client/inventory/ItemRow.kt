package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_next_check_row
import com.floribe2000.climbinggear.client.resources.inventory_not_checked
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import org.jetbrains.compose.resources.stringResource

/** One item in a list. The [modifier] says what happens when it is touched. */
@Composable
internal fun ItemRow(
    row: ItemWithStatus,
    modifier: Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    ListItem(
        overlineContent = {
            Text(row.item.tagId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        },
        supportingContent = {
            val nextCheck = row.nextCheck
            Text(
                when {
                    nextCheck != null -> stringResource(Res.string.inventory_next_check_row, formatDate(nextCheck))
                    row.item.lastInspectionDate == null -> stringResource(Res.string.inventory_not_checked)
                    else -> categoryLabel(row.item.category)
                },
            )
        },
        leadingContent = leadingContent,
        trailingContent = { StatusChips(row.shownStatuses) },
        modifier = modifier,
    ) {
        Text(itemTitle(row.item))
    }
}

@Composable
internal fun StatusChips(statuses: Set<DerivedStatus>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
        statuses.forEach { StatusChip(it) }
    }
}
