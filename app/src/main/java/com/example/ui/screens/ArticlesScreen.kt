package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArticleCategory
import com.example.data.MemberArticle
import com.example.data.OrgContent
import com.example.data.UiState
import com.example.ui.components.DrawableBannerImage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OrderTagChip

@Composable
fun ArticlesScreen(
    articlesState: UiState<List<MemberArticle>>,
    searchQuery: String,
    selectedCategory: ArticleCategory?,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (ArticleCategory?) -> Unit,
    onWriteArticle: () -> Unit,
    onReadArticle: (MemberArticle) -> Unit,
    contentPadding: PaddingValues,
) {
    val filteredArticles = remember(articlesState, searchQuery, selectedCategory) {
        val list = (articlesState as? UiState.Success)?.data.orEmpty()
        val q = searchQuery.trim().lowercase()
        list.filter { article ->
            val catMatch = selectedCategory == null ||
                article.category.equals(selectedCategory.label, ignoreCase = true)
            val textMatch = q.isEmpty() ||
                article.title.lowercase().contains(q) ||
                article.body.lowercase().contains(q) ||
                article.authorName.lowercase().contains(q)
            catMatch && textMatch
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp),
                ) {
                    DrawableBannerImage(
                        resId = R.drawable.img_membership_hall_1798658672922,
                        contentDescription = stringResource(R.string.cd_articles_banner),
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x440A1426), Color(0xCC0A1426)),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            text = "LIVE COMMUNITY PRESS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF5DF9E),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Member Articles",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                        )
                        Text(
                            text = "Write updates, reflections, and notes everyone can read.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE7EBF3),
                        )
                    }
                }
            }

            item(key = "controls") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onWriteArticle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("articles_write_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Create,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_write_article))
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search articles or authors") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.cd_search),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("articles_search_input"),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { onCategorySelect(null) },
                            label = { Text("All") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                        ArticleCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { onCategorySelect(if (selectedCategory == category) null else category) },
                                label = { Text(category.label) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }

            when (articlesState) {
                UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "error") {
                        EmptyStateCard(
                            icon = Icons.Rounded.ErrorOutline,
                            title = "Could not load articles",
                            subtitle = articlesState.message,
                            buttonLabel = stringResource(R.string.action_write_article),
                            onButtonClick = onWriteArticle,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                is UiState.Success -> {
                    if (filteredArticles.isEmpty()) {
                        item(key = "empty") {
                            val hasFilters = searchQuery.isNotBlank() || selectedCategory != null
                            EmptyStateCard(
                                icon = Icons.Outlined.Article,
                                title = stringResource(
                                    if (hasFilters) R.string.empty_articles_filter_title
                                    else R.string.empty_articles_title,
                                ),
                                subtitle = stringResource(
                                    if (hasFilters) R.string.empty_articles_filter_subtitle
                                    else R.string.empty_articles_subtitle,
                                ),
                                buttonLabel = if (hasFilters) "Clear Filters" else stringResource(R.string.action_write_article),
                                onButtonClick = {
                                    if (hasFilters) {
                                        onSearchChange("")
                                        onCategorySelect(null)
                                    } else {
                                        onWriteArticle()
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    } else {
                        items(filteredArticles, key = { it.id }) { article ->
                            ArticleListCard(
                                article = article,
                                onClick = { onReadArticle(article) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArticleListCard(
    article: MemberArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("article_card_${article.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OrderTagChip(label = article.category)
                Text(
                    text = "${OrgContent.formatTimestamp(article.createdAt)} · ${article.readMinutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = article.excerpt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "By ${article.authorName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
