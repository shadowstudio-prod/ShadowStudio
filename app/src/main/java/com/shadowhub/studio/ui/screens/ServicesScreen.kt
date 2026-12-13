package com.shadowhub.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.OpenInBrowser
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shadowhub.studio.R
import com.shadowhub.studio.data.model.AppDisplayInfo
import com.shadowhub.studio.data.model.AppStatus
import com.shadowhub.studio.ui.theme.ShadowBackground
import com.shadowhub.studio.ui.theme.ShadowError
import com.shadowhub.studio.ui.theme.ShadowPrimary
import com.shadowhub.studio.ui.theme.ShadowSuccess
import com.shadowhub.studio.ui.theme.ShadowSurface
import com.shadowhub.studio.ui.theme.getServiceColor
import com.shadowhub.studio.ui.viewmodel.ServicesViewModel

@Composable
fun ServicesScreen(
    onServiceClick: (String) -> Unit,
    viewModel: ServicesViewModel = hiltViewModel()
) {
    val services        by viewModel.services.collectAsState()
    val serviceStatuses by viewModel.serviceStatuses.collectAsState()
    val isRefreshing    by viewModel.isRefreshing.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShadowBackground)
    ) {
        LazyColumn(
            modifier            = Modifier.fillMaxSize(),
            contentPadding      = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ServicesHeaderSection(
                    onlineCount = serviceStatuses.count { it.value.isOnline },
                    totalCount  = services.size
                )
            }
            item {
                QuickStatsRowServices(
                    onlineCount  = serviceStatuses.count { it.value.isOnline },
                    offlineCount = serviceStatuses.count { !it.value.isOnline }
                )
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
            items(services) { info ->
                val status = serviceStatuses[info.id] ?: AppStatus(info.id)
                ServiceItemCard(
                    info           = info,
                    status         = status,
                    isLoading      = isRefreshing,
                    onServiceClick = if (info.openInWebView) {{ onServiceClick(info.id) }} else null
                )
            }
            item { Spacer(modifier = Modifier.height(80.dp)) }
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
                    modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.home_refresh))
            }
        }
    }
}

@Composable
private fun ServicesHeaderSection(onlineCount: Int, totalCount: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text  = stringResource(R.string.services_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text  = "$onlineCount of $totalCount services online",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickStatsRowServices(onlineCount: Int, offlineCount: Int) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ServicesStatCard(
            title    = stringResource(R.string.home_services_online),
            count    = onlineCount,
            color    = ShadowSuccess,
            modifier = Modifier.weight(1f)
        )
        ServicesStatCard(
            title    = stringResource(R.string.home_services_offline),
            count    = offlineCount,
            color    = if (offlineCount > 0) ShadowError else ShadowSuccess.copy(alpha = 0.5f),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ServicesStatCard(title: String, count: Int, color: Color, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors   = CardDefaults.cardColors(containerColor = ShadowSurface),
        shape    = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier            = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = count.toString(), style = MaterialTheme.typography.headlineLarge, color = color)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ServiceItemCard(
    info           : AppDisplayInfo,
    status         : AppStatus,
    isLoading      : Boolean,
    onServiceClick : (() -> Unit)?
) {
    val serviceColor = getServiceColor(info.id)

    Card(
        modifier  = Modifier
            .fillMaxWidth()
            .then(if (onServiceClick != null) Modifier.clickable(onClick = onServiceClick) else Modifier),
        colors    = CardDefaults.cardColors(containerColor = ShadowSurface),
        shape     = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier         = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(serviceColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter            = painterResource(info.iconResId),
                    contentDescription = null,
                    modifier           = Modifier.size(28.dp),
                    tint               = serviceColor
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text     = info.name,
                    style    = MaterialTheme.typography.titleMedium,
                    color    = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text     = info.description,
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (onServiceClick != null) {
                Icon(
                    imageVector        = Icons.Outlined.OpenInBrowser,
                    contentDescription = "Opens in app",
                    tint               = serviceColor.copy(alpha = 0.7f),
                    modifier           = Modifier.size(18.dp).padding(end = 4.dp)
                )
            }
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = serviceColor
                )
            } else {
                Icon(
                    imageVector        = if (status.isOnline) Icons.Outlined.CheckCircle else Icons.Outlined.Error,
                    contentDescription = if (status.isOnline) "Online" else "Offline",
                    tint               = if (status.isOnline) ShadowSuccess else ShadowError,
                    modifier           = Modifier.size(24.dp)
                )
            }
        }
    }
}
