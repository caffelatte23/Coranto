package io.github.caffelatte23.coranto.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.caffelatte23.coranto.Container
import io.github.caffelatte23.coranto.home.HomeFilter
import io.github.caffelatte23.coranto.opener
import io.github.caffelatte23.coranto.rememberMenuHost
import io.github.caffelatte23.coranto.rememberOnOpen
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.SnackHost
import io.github.caffelatte23.coranto.ui.SnackState
import io.github.caffelatte23.coranto.ui.Swipes

@Composable
internal fun SearchRoute(
    container: Container,
    onBack: () -> Unit,
    model: SearchViewModel = viewModel { SearchViewModel(container.articleSearch, container.db.articleDao()) },
    onOnlySource: (HomeFilter.BySource) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    var saved by rememberSaveable { mutableStateOf<SearchHits?>(null) }
    LaunchedEffect(model) {
        saved?.let(model::restore)
        model.hits.collect { if (!it.searching) saved = it.takeIf { hits -> hits.query.isNotEmpty() } }
    }
    val snack = remember { SnackState() }
    val swipes = remember(container, snack) { Swipes(container.actions, snack) }
    val open = opener(container, rememberOnOpen(container, snack) {})
    val host = rememberMenuHost(container, swipes, onBrowse = {}, onOnlySource)
    val now = remember(state) { System.currentTimeMillis() }
    Box {
        SearchScreen(
            state,
            onSearch = model::search,
            onClear = model::clear,
            onBack = onBack,
            onOpen = open,
            modifier = Modifier.background(CorantoTheme.colors.bg).safeDrawingPadding(),
            menu = host.menu,
            now = now,
        )
        host.Show { id -> state.cards.find { it.id == id } }
        SnackHost(snack, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp))
    }
}
