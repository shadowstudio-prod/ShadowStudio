package com.shadowhub.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shadowhub.studio.R
import com.shadowhub.studio.ui.theme.ShadowBackground
import com.shadowhub.studio.ui.theme.ShadowError
import com.shadowhub.studio.ui.theme.ShadowPrimary
import com.shadowhub.studio.ui.theme.ShadowSuccess
import com.shadowhub.studio.ui.theme.ShadowSurface
import com.shadowhub.studio.ui.viewmodel.HomeViewModel

/**
 * Dashboard: welcome block with the overall status, two wide horizontal tiles stacked one above
 * the other (Apps and Services, each "online / total" and tappable), and the Refresh button.
 * The entry lists live on the Apps and Services screens.
 */
@Composable
fun HomeScreen(
    onAppsClick: () -> Unit,
    onServicesClick: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val apps         by viewModel.apps.collectAsState()
    val services     by viewModel.services.collectAsState()
    val statuses     by viewModel.statuses.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    // Counted from the visible lists, so a hidden entry's old status cannot inflate a total.
    val appsOnline     = apps.count { statuses[it.id]?.isOnline == true }
    val servicesOnline = services.count { statuses[it.id]?.isOnline == true }
    val checked        = statuses.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShadowBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            WelcomeSection(
                onlineCount = appsOnline + servicesOnline,
                totalCount  = apps.size + services.size
            )
            Spacer(modifier = Modifier.height(12.dp))
            // The tiles share the rest of the screen height; the bottom padding keeps them clear of Refresh.
            Column(
                modifier            = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatusTile(
                    title    = stringResource(R.string.apps_title),
                    icon     = Icons.Outlined.Apps,
                    online   = appsOnline,
                    total    = apps.size,
                    checked  = checked,
                    onClick  = onAppsClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                StatusTile(
                    title    = stringResource(R.string.services_title),
                    icon     = Icons.Outlined.Storage,
                    online   = servicesOnline,
                    total    = services.size,
                    checked  = checked,
                    onClick  = onServicesClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }

        FloatingActionButton(
            onClick        = { viewModel.refreshStatuses() },
            modifier       = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = ShadowPrimary
        ) {
            if (isRefreshing) {
                CircularProgressIndicator(
                    modifier    = Modifier.size(24.dp),
                    color       = Color.White,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.home_refresh))
            }
        }
    }
}

@Composable
private fun WelcomeSection(onlineCount: Int, totalCount: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text  = stringResource(R.string.home_welcome),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text  = stringResource(R.string.home_overall_status, onlineCount, totalCount),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** A wide, tappable status tile (ripple via the clickable Card): icon on the left, title and "online/total Online" on the right. */
@Composable
private fun StatusTile(
    title    : String,
    icon     : ImageVector,
    online   : Int,
    total    : Int,
    checked  : Boolean,
    onClick  : () -> Unit,
    modifier : Modifier
) {
    val countColor = when {
        !checked || total == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
        online == total        -> ShadowSuccess
        else                   -> ShadowError
    }
    // Before the first check finishes there is no real count yet, so show a dash, not "0".
    val shownOnline  = if (checked) online.toString() else "–"
    val onlineLabel  = stringResource(R.string.home_online_label)
    val bigNumber    = MaterialTheme.typography.headlineLarge.toSpanStyle()

    Card(
        onClick   = onClick,
        modifier  = modifier,
        colors    = CardDefaults.cardColors(containerColor = ShadowSurface),
        shape     = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier          = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier         = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ShadowPrimary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector        = icon,
                    contentDescription = null,
                    modifier           = Modifier.size(36.dp),
                    tint               = ShadowPrimary
                )
            }
            Spacer(modifier = Modifier.width(24.dp))
            Column {
                Text(
                    text  = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text  = buildAnnotatedString {
                        withStyle(bigNumber) { append("$shownOnline/$total") }
                        append(" $onlineLabel")
                    },
                    style     = MaterialTheme.typography.titleMedium,
                    color     = countColor,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}
