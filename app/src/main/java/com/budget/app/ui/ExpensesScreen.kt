package com.budget.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.budget.app.data.TransactionEntity
import com.budget.app.domain.formatMoney

private const val FILTER_ALL = -1L
private const val FILTER_NONE = -2L

@Composable
fun ExpensesScreen(
    state: HomeState,
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    var filterId by rememberSaveable { mutableStateOf(FILTER_ALL) }
    val cs = MaterialTheme.colorScheme

    val indexed = state.categories.withIndex().associateBy { it.value.id }
    val filterOptions = buildList {
        add(FILTER_ALL to s.filterAll)
        state.categories.filter { !it.isSavings }.forEach { c ->
            add(c.id to localizedCategoryName(c.name, s.language))
        }
        add(FILTER_NONE to s.filterNone)
    }

    val rows = state.transactions.filter { tx ->
        when (filterId) {
            FILTER_ALL -> true
            FILTER_NONE -> tx.categoryId == null
            else -> tx.categoryId == filterId
        }
    }

    Column(modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
            Text(
                s.readFromNotifications,
                style = MaterialTheme.typography.labelLarge,
                color = cs.onSurfaceVariant
            )
            Text(s.expensesTitle, style = MaterialTheme.typography.headlineLarge)
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filterOptions, key = { it.first }) { (id, label) ->
                FilterChip(
                    selected = id == filterId,
                    onClick = { filterId = id },
                    label = { Text(label) },
                    shape = RoundedCornerShape(100)
                )
            }
        }

        if (rows.isEmpty()) {
            Text(
                s.expensesEmpty,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(24.dp)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(rows, key = { it.id }) { tx ->
                val entry = indexed[tx.categoryId]
                val category = entry?.value
                val colors = catColors(category, entry?.index ?: 0)
                val categoryName = category?.let { localizedCategoryName(it.name, s.language) } ?: s.filterNone
                Surface(
                    onClick = { onTransactionClick(tx) },
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainer
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(categoryIcon(category), colors.container, colors.content)
                        Column(Modifier.weight(1f)) {
                            Text(
                                tx.merchant,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "$categoryName · ${formatWhen(tx.timestamp, s)} · ${tx.source}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text("−${formatMoney(tx.amountKopecks)}", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
