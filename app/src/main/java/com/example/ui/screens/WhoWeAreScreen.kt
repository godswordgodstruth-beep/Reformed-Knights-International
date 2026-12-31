package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.OrgContent
import com.example.ui.components.ContactActionsRow
import com.example.ui.components.DrawableBannerImage
import com.example.ui.components.HeraldicDivider
import com.example.ui.components.IntentActions
import com.example.ui.components.OrderCrestBadge

@Composable
fun WhoWeAreScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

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
                bottom = contentPadding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(225.dp),
                ) {
                    DrawableBannerImage(
                        resId = R.drawable.img_hero_banner_1798658672083,
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x660A1426), Color(0xD90A1426)),
                                ),
                            ),
                    )
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .testTag("who_we_are_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OrderCrestBadge(size = 52.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "WHO WE ARE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFF5DF9E),
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = OrgContent.ORG_FULL_NAME,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "“${OrgContent.MOTTO}”",
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = Color(0xFFEDF0F7),
                        )
                    }
                }
            }

            item(key = "sec_who") {
                MissionSectionCard(
                    title = "Who We Are",
                    body = "We are a Christian community and fellowship committed to leaving our homes, towns, and country better than we found them. We are not a museum piece and not a protest movement — we are everyday people who care deeply about faith, family, and honest community life.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item(key = "sec_believe") {
                MissionSectionCard(
                    title = "What We Believe",
                    body = "We believe Christ is the truth, and that truth is meant to be shared — not shouted or weaponized, but carried into the world with patience, mercy, and a hand held out. We believe strong communities are built on faith, character, care for our children, and love for one another.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item(key = "sec_serve") {
                MissionSectionCard(
                    title = "Who We Serve",
                    body = "Everyday people: the family that goes to church and wonders what the future will look like for their kids, the tradesman who loves his hometown, the young person looking for purpose, the small congregation, the small business, and the neighbor who needs a hand.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item(key = "sec_work") {
                MissionSectionCard(
                    title = "How We Work",
                    body = "We work in the open through fellowship, service, writing, and constructive community effort. We believe in reform over revenge — bringing thoughtful proposals instead of only complaints, and choosing to fix what is broken rather than tear it down.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item(key = "divider") {
                HeraldicDivider(modifier = Modifier.padding(horizontal = 24.dp))
            }

            item(key = "invite") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "OUR INVITATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Bring your questions — we welcome honest conversation.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Email us at ${OrgContent.CONTACT_EMAIL} or text us directly at ${OrgContent.CONTACT_PHONE_DISPLAY}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ContactActionsRow(onMessage = onMessage)
                        OutlinedButton(
                            onClick = { IntentActions.openWebsite(context, onError = onMessage) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_visit_website))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionSectionCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
