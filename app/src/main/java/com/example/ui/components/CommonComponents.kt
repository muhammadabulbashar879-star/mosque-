package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountStatus
import com.example.data.BangladeshRegions
import com.example.data.Committee
import com.example.data.CurrencyFmt
import com.example.data.GlobalAd
import com.example.data.GlobalAnnouncement
import com.example.data.LocalAppLanguage
import com.example.data.Member
import com.example.data.MemberCategory
import com.example.data.MemberContact
import com.example.data.SubscriptionRequest
import com.example.ui.theme.IslamicGreenDeep
import com.example.ui.theme.MadinahGold
import com.example.ui.theme.SemanticError
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticWarning
import com.example.util.ImageUtils
import com.example.viewmodel.MonthlyChartPoint
import kotlinx.coroutines.delay

@Composable
fun MadinahBrandLogo(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.img_masjid_care_logo),
        contentDescription = "মসজিদ কেয়ার লোগো",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.22f))
    )
}

@Composable
fun StatusPill(label: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StatMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    subtitle: String? = null,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val cardElevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    val cardShape = MaterialTheme.shapes.medium

    val cardContent: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!actionLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = accentColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = actionIcon ?: AppIcons.PictureAsPdf,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            colors = cardColors,
            elevation = cardElevation,
            shape = cardShape
        ) {
            cardContent()
        }
    } else {
        Card(
            modifier = modifier,
            colors = cardColors,
            elevation = cardElevation,
            shape = cardShape
        ) {
            cardContent()
        }
    }
}

@Composable
fun ScrollingAnnouncementBanner(announcements: List<GlobalAnnouncement>) {
    if (announcements.isEmpty()) return
    val tickerText = announcements.joinToString("   ✦   ") { "${it.title}: ${it.message}" }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = AppIcons.Campaign,
                contentDescription = "ঘোষণা",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = tickerText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .basicMarquee()
            )
        }
    }
}

@Composable
fun AutoSlidingAdCarousel(
    ads: List<GlobalAd>,
    modifier: Modifier = Modifier
) {
    if (ads.isEmpty()) return
    val context = LocalContext.current
    val isEn = LocalAppLanguage.current.isEn
    val pagerState = rememberPagerState(pageCount = { ads.size })
    var selectedAdForDetails by remember { mutableStateOf<GlobalAd?>(null) }

    LaunchedEffect(ads.size) {
        if (ads.size > 1) {
            while (true) {
                delay(3800L)
                if (!pagerState.isScrollInProgress) {
                    val nextPage = (pagerState.currentPage + 1) % ads.size
                    pagerState.animateScrollToPage(nextPage)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("auto_sliding_ad_carousel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = 10.dp
        ) { page ->
            val ad = ads[page]
            val bannerBitmap = remember(ad.imageData) { ImageUtils.decodeBase64ToImageBitmap(ad.imageData) }

            val handleAdTap: () -> Unit = {
                val target = ad.targetPhoneOrUrl.trim()
                when {
                    target.startsWith("http://", ignoreCase = true) ||
                        target.startsWith("https://", ignoreCase = true) -> {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                    }
                    target.any { it.isDigit() } && target.length >= 6 -> {
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$target"))) }
                    }
                    else -> selectedAdForDetails = ad
                }
            }

            if (bannerBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, MadinahGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .clickable(onClick = handleAdTap)
                ) {
                    Image(
                        bitmap = bannerBitmap,
                        contentDescription = ad.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.08f),
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )
                    Surface(
                        color = MadinahGold,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = if (isEn) "Sponsored" else "বিজ্ঞাপন",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ad.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (ad.subtitle.isNotBlank()) {
                                Text(
                                    text = ad.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = ad.sponsorName + if (ad.targetPhoneOrUrl.isNotBlank()) " • ${ad.targetPhoneOrUrl}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MadinahGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (ad.ctaLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = IslamicGreenDeep,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = ad.ctaLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                GlobalAdBannerCard(ad = ad, onClick = handleAdTap)
            }
        }

        if (ads.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(ads.size) { idx ->
                    val selected = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = if (selected) 18.dp else 7.dp, height = 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) IslamicGreenDeep
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }
        }
    }

    selectedAdForDetails?.let { ad ->
        AlertDialog(
            onDismissRequest = { selectedAdForDetails = null },
            title = { Text(ad.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (ad.subtitle.isNotBlank()) Text(ad.subtitle)
                    Text("${if (isEn) "Sponsor" else "স্পন্সর"}: ${ad.sponsorName}", fontWeight = FontWeight.SemiBold)
                    if (ad.targetPhoneOrUrl.isNotBlank()) {
                        Text("${if (isEn) "Contact / Link" else "যোগাযোগ"}: ${ad.targetPhoneOrUrl}")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAdForDetails = null }) {
                    Text(if (isEn) "Close" else "বন্ধ করুন")
                }
            }
        )
    }
}

@Composable
fun GlobalAdBannerCard(ad: GlobalAd, onClick: () -> Unit = {}) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MadinahGold.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MadinahGold.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(AppIcons.Storefront, contentDescription = "বিজ্ঞাপন", tint = MadinahGold)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ad.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (ad.subtitle.isNotBlank()) {
                    Text(
                        text = ad.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Text(
                    text = "স্পন্সর: ${ad.sponsorName} • ${ad.targetPhoneOrUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            StatusPill(label = ad.ctaLabel.ifBlank { "বিজ্ঞাপন" }, color = MadinahGold)
        }
    }
}

@Composable
fun ReadOnlyExpiredBanner(status: AccountStatus, expiryStr: String) {
    val isSuspended = status == AccountStatus.SUSPENDED
    val color = if (isSuspended) SemanticError else SemanticWarning
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, color.copy(alpha = 0.4f), MaterialTheme.shapes.medium)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = "রিড-অনলি", tint = color)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isSuspended) "কমিটি অ্যাকাউন্ট সাময়িক স্থগিত (Read-Only)" else "সাবস্ক্রিপশন মেয়াদোত্তীর্ণ — রিড-অনলি মোড",
                    style = MaterialTheme.typography.titleSmall,
                    color = color
                )
                Text(
                    text = "মেয়াদ: $expiryStr। আপনার পূর্বের সকল ঐতিহাসিক তথ্য সুরক্ষিত আছে; নতুন এন্ট্রি করতে নবায়ন করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun MonthlyFinanceBarChart(
    points: List<MonthlyChartPoint>,
    modifier: Modifier = Modifier
) {
    val incomeColor = SemanticSuccess
    val expenseColor = SemanticError
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("মাসিক আয় ও ব্যয় বিশ্লেষণ", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot("আয়", incomeColor)
                    LegendDot("ব্যয়", expenseColor)
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            val maxVal = points.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1000L) ?: 1000L
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val count = points.size.coerceAtLeast(1)
                val slotW = size.width / count
                val barW = (slotW * 0.28f).coerceAtMost(24.dp.toPx())
                val chartH = size.height - 8.dp.toPx()

                // Horizontal guidelines
                for (step in 0..3) {
                    val y = chartH * (step / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                points.forEachIndexed { idx, pt ->
                    val centerX = slotW * idx + slotW / 2f
                    val incH = (pt.income.toFloat() / maxVal.toFloat()) * chartH
                    val expH = (pt.expense.toFloat() / maxVal.toFloat()) * chartH

                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(centerX - barW - 3.dp.toPx(), chartH - incH),
                        size = Size(barW, incH.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(centerX + 3.dp.toPx(), chartH - expH),
                        size = Size(barW, expH.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEach { pt ->
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CommitteeStatusDonutChart(
    active: Int,
    trial: Int,
    expired: Int,
    inactive: Int,
    modifier: Modifier = Modifier
) {
    val total = (active + trial + expired + inactive).coerceAtLeast(1)
    val cActive = SemanticSuccess
    val cTrial = Color(0xFF0284C7)
    val cExpired = SemanticWarning
    val cInactive = SemanticError

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Butt)
                    var start = -90f
                    val segments = listOf(
                        active to cActive,
                        trial to cTrial,
                        expired to cExpired,
                        inactive to cInactive
                    )
                    if (active + trial + expired + inactive == 0) {
                        drawArc(Color.Gray.copy(alpha = 0.2f), 0f, 360f, false, style = stroke)
                    } else {
                        segments.forEach { (count, color) ->
                            if (count > 0) {
                                val sweep = (count.toFloat() / total.toFloat()) * 360f
                                drawArc(color, start, sweep, false, style = stroke)
                                start += sweep
                            }
                        }
                    }
                }
                Text(
                    text = "${active + trial + expired + inactive}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("কমিটি স্ট্যাটাস অনুপাত", style = MaterialTheme.typography.titleSmall)
                LegendDot("সক্রিয় ($active)", cActive)
                LegendDot("ট্রায়াল ($trial)", cTrial)
                LegendDot("মেয়াদোত্তীর্ণ/গ্রেস ($expired)", cExpired)
                LegendDot("নিষ্ক্রিয়/স্থগিত ($inactive)", cInactive)
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DistrictSelectorField(
    selectedDistrict: String,
    onDistrictSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("district_selector")
            .clickable {
                searchQuery = ""
                showPicker = true
            },
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "জেলা (৬৪ জেলার তালিকা)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = selectedDistrict.ifBlank { "জেলা নির্বাচন করুন" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "পরিবর্তন ▾",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (showPicker) {
        val filtered = remember(searchQuery) {
            val q = searchQuery.trim()
            if (q.isEmpty()) BangladeshRegions.districts
            else BangladeshRegions.districts.filter { it.contains(q, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("বাংলাদেশের ৬৪ জেলা (${BangladeshRegions.districts.size})") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("জেলার নাম খুঁজুন...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "খুঁজুন") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("district_search_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        items(filtered, key = { it }) { districtName ->
                            val isSelected = districtName == selectedDistrict
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDistrictSelected(districtName)
                                        showPicker = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = districtName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "নির্বাচিত",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("বন্ধ করুন")
                }
            }
        )
    }
}

private data class ShowcasePerson(
    val id: String,
    val name: String,
    val designation: String,
    val codeLabel: String,
    val phoneLine: String,
    val detailLine: String,
    val photoData: String?,
    val accentColor: Color,
    val isLeadership: Boolean
)

@Composable
fun LeadershipAndMembersShowcaseSlider(
    committee: Committee?,
    members: List<Member>,
    contactsMap: Map<String, MemberContact> = emptyMap(),
    canViewPoorPii: Boolean = false,
    onViewAllMembers: () -> Unit,
    onEditCommitteePhotos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEn = LocalAppLanguage.current.isEn
    val people = remember(committee, members, contactsMap, canViewPoorPii, isEn) {
        val list = mutableListOf<ShowcasePerson>()
        val c = committee
        val committeeLocation = listOfNotNull(
            c?.upazila?.takeIf { it.isNotBlank() },
            c?.district?.takeIf { it.isNotBlank() }
        ).joinToString(", ")

        if (c != null && c.chairmanName.isNotBlank()) {
            val matchedPhoto = c.chairmanPhotoData?.takeIf { it.isNotBlank() }
                ?: members.firstOrNull {
                    it.fullName.trim().equals(c.chairmanName.trim(), ignoreCase = true) && !it.photoData.isNullOrBlank()
                }?.photoData
            list.add(
                ShowcasePerson(
                    id = "leader_chairman",
                    name = c.chairmanName.trim(),
                    designation = if (isEn) "President • Committee" else "সভাপতি • পরিচালনা পর্ষদ",
                    codeLabel = "${c.name.ifBlank { "কমিটি" }} (${c.committeeCode})",
                    phoneLine = c.mobile.ifBlank { if (isEn) "Mobile: —" else "মোবাইল: —" },
                    detailLine = committeeLocation.ifBlank { c.fullAddress.ifBlank { c.typeEnum.bnLabel } },
                    photoData = matchedPhoto,
                    accentColor = MadinahGold,
                    isLeadership = true
                )
            )
        }
        if (c != null && c.secretaryName.isNotBlank()) {
            val matchedPhoto = c.secretaryPhotoData?.takeIf { it.isNotBlank() }
                ?: members.firstOrNull {
                    it.fullName.trim().equals(c.secretaryName.trim(), ignoreCase = true) && !it.photoData.isNullOrBlank()
                }?.photoData
            list.add(
                ShowcasePerson(
                    id = "leader_secretary",
                    name = c.secretaryName.trim(),
                    designation = if (isEn) "Secretary • Committee" else "সেক্রেটারি • পরিচালনা পর্ষদ",
                    codeLabel = "${c.name.ifBlank { "কমিটি" }} (${c.committeeCode})",
                    phoneLine = c.mobile.ifBlank { if (isEn) "Mobile: —" else "মোবাইল: —" },
                    detailLine = committeeLocation.ifBlank { c.fullAddress.ifBlank { c.typeEnum.bnLabel } },
                    photoData = matchedPhoto,
                    accentColor = SemanticInfo,
                    isLeadership = true
                )
            )
        }
        val orderedMembers = members.sortedByDescending { !it.photoData.isNullOrBlank() }
        orderedMembers.forEach { m ->
            val accent = when (m.categoryEnum) {
                MemberCategory.DONOR, MemberCategory.LIFETIME -> MadinahGold
                else -> IslamicGreenDeep
            }
            val isPoorProtected = (m.categoryEnum == MemberCategory.POOR || m.categoryEnum == MemberCategory.EXTREMELY_POOR) && !canViewPoorPii
            val contact = contactsMap[m.id]
            val phoneText = when {
                isPoorProtected -> if (isEn) "Protected contact" else "যোগাযোগ গোপনীয় সুরক্ষিত"
                !contact?.mobile.isNullOrBlank() -> contact!!.mobile
                else -> if (isEn) "Mobile: —" else "মোবাইল: —"
            }
            val addrPart = if (!isPoorProtected && !contact?.address.isNullOrBlank()) {
                contact!!.address
            } else {
                if (m.monthlyContribution > 0L) {
                    (if (isEn) "Monthly Fee: " else "মাসিক চাঁদা: ") + CurrencyFmt.formatBdt(m.monthlyContribution)
                } else {
                    (if (isEn) "Joined: " else "যোগদান: ") + m.joiningDateStr.ifBlank { "—" }
                }
            }
            list.add(
                ShowcasePerson(
                    id = "member_${m.id}",
                    name = m.fullName,
                    designation = if (isEn) "Member • ${m.categoryEnum.bnLabel}" else "সদস্য • ${m.categoryEnum.bnLabel}",
                    codeLabel = if (isEn) "ID: ${m.memberCode}" else "সদস্য আইডি: ${m.memberCode}",
                    phoneLine = phoneText,
                    detailLine = addrPart,
                    photoData = m.photoData,
                    accentColor = accent,
                    isLeadership = false
                )
            )
        }
        list
    }

    if (people.isEmpty()) return

    var selectedPerson by remember { mutableStateOf<ShowcasePerson?>(null) }
    val pagerState = rememberPagerState(pageCount = { people.size })

    LaunchedEffect(people.size, selectedPerson) {
        if (people.size > 1 && selectedPerson == null) {
            while (true) {
                delay(3200L)
                if (!pagerState.isScrollInProgress && selectedPerson == null) {
                    val nextPage = (pagerState.currentPage + 1) % people.size
                    pagerState.animateScrollToPage(nextPage)
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, IslamicGreenDeep.copy(alpha = 0.25f), MaterialTheme.shapes.medium)
            .testTag("leadership_members_profile_slider")
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MadinahGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Groups,
                            contentDescription = null,
                            tint = MadinahGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isEn) "Committee & Member Profiles" else "সভাপতি, সেক্রেটারি ও সদস্য প্রোফাইল",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${pagerState.currentPage + 1} / ${people.size} • " +
                                (if (isEn) "Auto sliding profiles" else "প্রোফাইল স্লাইড প্রদর্শনী"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onViewAllMembers) {
                    Text(if (isEn) "All (${members.size})" else "সদস্য (${members.size})")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            HorizontalPager(
                state = pagerState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp),
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val person = people[page]
                val bmp = remember(person.photoData) { ImageUtils.decodeBase64ToImageBitmap(person.photoData) }

                Surface(
                    color = person.accentColor.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, person.accentColor.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                        .clickable { selectedPerson = person }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .border(2.5.dp, person.accentColor, CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(person.accentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = person.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = person.name.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = person.accentColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Surface(
                                color = person.accentColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = person.designation,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = person.accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                            }

                            Text(
                                text = person.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = person.codeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Phone,
                                    contentDescription = null,
                                    tint = person.accentColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = person.phoneLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (person.detailLine.isNotBlank()) {
                                    Text(
                                        text = " • ${person.detailLine}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (people.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                val visibleDots = people.size.coerceAtMost(10)
                val activeDot = if (people.size <= 10) pagerState.currentPage else (pagerState.currentPage * 10 / people.size)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(visibleDots) { idx ->
                        val selected = activeDot == idx
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(width = if (selected) 16.dp else 6.dp, height = 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) IslamicGreenDeep
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
            }
        }
    }

    selectedPerson?.let { person ->
        val bigBmp = remember(person.photoData) { ImageUtils.decodeBase64ToImageBitmap(person.photoData) }
        AlertDialog(
            onDismissRequest = { selectedPerson = null },
            title = { Text(person.name) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(108.dp)
                            .border(3.dp, person.accentColor, CircleShape)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(person.accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bigBmp != null) {
                            Image(
                                bitmap = bigBmp,
                                contentDescription = person.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = person.name.take(1).uppercase(),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = person.accentColor
                            )
                        }
                    }
                    StatusPill(label = person.designation, color = person.accentColor)
                    Text(person.codeLabel, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    Text(person.phoneLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (person.detailLine.isNotBlank()) {
                        Text(person.detailLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val isLeadership = person.isLeadership
                    selectedPerson = null
                    if (isLeadership) onEditCommitteePhotos() else onViewAllMembers()
                }) {
                    Text(
                        if (person.isLeadership) {
                            if (isEn) "Committee Profile / Photo" else "ছবি / তথ্য সম্পাদনা"
                        } else {
                            if (isEn) "Open Members" else "সদস্য তালিকা দেখুন"
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPerson = null }) {
                    Text(if (isEn) "Close" else "বন্ধ করুন")
                }
            }
        )
    }
}
