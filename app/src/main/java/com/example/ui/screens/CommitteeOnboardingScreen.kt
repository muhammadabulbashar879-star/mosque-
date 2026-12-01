package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.components.AppIcons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BangladeshRegions
import com.example.data.CommitteeType
import com.example.data.ResolvedSession
import com.example.ui.components.DistrictSelectorField
import com.example.ui.components.MadinahBrandLogo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommitteeOnboardingScreen(
    session: ResolvedSession,
    isBusy: Boolean,
    onRegisterTrialCommittee: (
        name: String,
        type: CommitteeType,
        district: String,
        upazila: String,
        unionName: String,
        fullAddress: String,
        chairmanName: String,
        secretaryName: String,
        mobile: String
    ) -> Unit,
    onRefreshSession: () -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(CommitteeType.BOTH) }
    var district by remember { mutableStateOf(BangladeshRegions.districts.first()) }
    var upazila by remember { mutableStateOf("") }
    var unionName by remember { mutableStateOf("") }
    var fullAddress by remember { mutableStateOf("") }
    var chairmanName by remember { mutableStateOf("") }
    var secretaryName by remember { mutableStateOf(session.displayName) }
    var mobile by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MadinahBrandLogo(size = 44.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("স্বাগতম, ${session.displayName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(session.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row {
                        IconButton(onClick = onRefreshSession) {
                            Icon(Icons.Default.Refresh, contentDescription = "পুনরায় যাচাই")
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(AppIcons.Logout, contentDescription = "লগআউট")
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("আপনার ইমেইল এখনো কোনো কমিটিতে যুক্ত হয়নি", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "যদি কোনো কমিটি অ্যাডমিন বা সুপার অ্যাডমিন আপনাকে যুক্ত করে থাকেন তবে রিফ্রেশ বাটনে চাপ দিন। অথবা নিচের ফর্ম পূরণ করে ১৪ দিনের ফ্রি ট্রায়ালে আপনার মসজিদ/গোরস্থান কমিটি নিবন্ধন করুন।",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = onRefreshSession) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("আমন্ত্রণ পুনরায় যাচাই করুন")
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("নতুন মসজিদ / গোরস্থান কমিটি নিবন্ধন (১৪ দিন ট্রায়াল)", style = MaterialTheme.typography.titleMedium)

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("মসজিদ বা গোরস্থানের নাম *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("কমিটির ধরন:", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CommitteeType.entries.forEach { t ->
                                FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.bnLabel) })
                            }
                        }

                        DistrictSelectorField(
                            selectedDistrict = district,
                            onDistrictSelected = { district = it }
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = upazila,
                                onValueChange = { upazila = it },
                                label = { Text("উপজেলা / থানা") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = unionName,
                                onValueChange = { unionName = it },
                                label = { Text("ইউনিয়ন / ওয়ার্ড") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = fullAddress,
                            onValueChange = { fullAddress = it },
                            label = { Text("সম্পূর্ণ ঠিকানা *") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = chairmanName,
                                onValueChange = { chairmanName = it },
                                label = { Text("সভাপতির নাম *") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = secretaryName,
                                onValueChange = { secretaryName = it },
                                label = { Text("সেক্রেটারির নাম") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = mobile,
                            onValueChange = { mobile = it },
                            label = { Text("মোবাইল নম্বর *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (err != null) {
                            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = {
                                if (name.isBlank() || fullAddress.isBlank() || chairmanName.isBlank() || mobile.isBlank()) {
                                    err = "অনুগ্রহ করে তারকা (*) চিহ্নিত সকল তথ্য পূরণ করুন"
                                    return@Button
                                }
                                err = null
                                onRegisterTrialCommittee(
                                    name, type, district, upazila, unionName, fullAddress, chairmanName, secretaryName, mobile
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("১৪ দিনের ফ্রি ট্রায়াল শুরু করুন")
                        }
                    }
                }
            }
        }
    }
}
