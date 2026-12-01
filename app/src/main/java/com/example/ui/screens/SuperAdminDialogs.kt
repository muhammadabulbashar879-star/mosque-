package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.AnnouncementPriority
import com.example.data.BangladeshRegions
import com.example.data.BillingCycle
import com.example.data.Committee
import com.example.data.CommitteeType
import com.example.data.CurrencyFmt
import com.example.data.SubscriptionPackage
import com.example.ui.components.AppIcons
import com.example.ui.components.DistrictSelectorField
import com.example.util.ImageUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateEditCommitteeDialog(
    existing: Committee?,
    packages: List<SubscriptionPackage>,
    onDismiss: () -> Unit,
    onSave: (
        committeeId: String?,
        name: String,
        type: CommitteeType,
        district: String,
        upazila: String,
        unionName: String,
        fullAddress: String,
        chairmanName: String,
        secretaryName: String,
        mobile: String,
        adminEmail: String,
        status: AccountStatus,
        pkg: SubscriptionPackage?
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.typeEnum ?: CommitteeType.BOTH) }
    var district by remember { mutableStateOf(existing?.district ?: BangladeshRegions.districts.first()) }
    var upazila by remember { mutableStateOf(existing?.upazila ?: "") }
    var unionName by remember { mutableStateOf(existing?.unionName ?: "") }
    var fullAddress by remember { mutableStateOf(existing?.fullAddress ?: "") }
    var chairman by remember { mutableStateOf(existing?.chairmanName ?: "") }
    var secretary by remember { mutableStateOf(existing?.secretaryName ?: "") }
    var mobile by remember { mutableStateOf(existing?.mobile ?: "") }
    var adminEmail by remember { mutableStateOf(existing?.adminEmail ?: "") }
    var status by remember { mutableStateOf(existing?.statusEnum ?: AccountStatus.TRIAL) }
    var selectedPkg by remember { mutableStateOf(packages.firstOrNull { it.id == existing?.packageId } ?: packages.firstOrNull()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "নতুন কমিটি তৈরি করুন" else "কমিটি তথ্য সম্পাদনা") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("কমিটির নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("ধরন:", style = MaterialTheme.typography.labelMedium)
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
                    OutlinedTextField(value = upazila, onValueChange = { upazila = it }, label = { Text("উপজেলা") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unionName, onValueChange = { unionName = it }, label = { Text("ইউনিয়ন") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = fullAddress, onValueChange = { fullAddress = it }, label = { Text("সম্পূর্ণ ঠিকানা *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = chairman, onValueChange = { chairman = it }, label = { Text("সভাপতি") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = secretary, onValueChange = { secretary = it }, label = { Text("সেক্রেটারি") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("মোবাইল নম্বর") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = adminEmail, onValueChange = { adminEmail = it }, label = { Text("কমিটি অ্যাডমিন Google ইমেইল *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("অ্যাকাউন্ট অবস্থা:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.bnLabel) })
                    }
                }
                if (existing == null && packages.isNotEmpty()) {
                    Text("প্যাকেজ নির্বাচন:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        packages.forEach { p ->
                            FilterChip(
                                selected = selectedPkg?.id == p.id,
                                onClick = { selectedPkg = p },
                                label = { Text("${p.name} (${CurrencyFmt.formatBdt(p.priceBdt)})") }
                            )
                        }
                    }
                }
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank() || fullAddress.isBlank() || adminEmail.isBlank()) {
                    err = "নাম, ঠিকানা ও অ্যাডমিন ইমেইল আবশ্যক"
                    return@Button
                }
                onSave(existing?.id, name, type, district, upazila, unionName, fullAddress, chairman, secretary, mobile, adminEmail, status, selectedPkg)
            }) { Text("সংরক্ষণ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PackageEditorDialog(
    existing: SubscriptionPackage?,
    onDismiss: () -> Unit,
    onSave: (String?, String, BillingCycle, Long, Long, Long, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var cycle by remember { mutableStateOf(existing?.cycleEnum ?: BillingCycle.MONTHLY) }
    var price by remember { mutableStateOf((existing?.priceBdt ?: 500L).toString()) }
    var days by remember { mutableStateOf((existing?.durationDays ?: 30L).toString()) }
    var maxMembers by remember { mutableStateOf((existing?.maxMembers ?: 500L).toString()) }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "নতুন সাবস্ক্রিপশন প্যাকেজ" else "প্যাকেজ সম্পাদনা") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("প্যাকেজের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BillingCycle.entries.forEach { c ->
                        FilterChip(selected = cycle == c, onClick = {
                            cycle = c
                            days = when (c) {
                                BillingCycle.TRIAL -> "14"
                                BillingCycle.MONTHLY -> "30"
                                BillingCycle.ANNUAL -> "365"
                            }
                        }, label = { Text(c.bnLabel) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it.filter { ch -> ch.isDigit() } }, label = { Text("মূল্য (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = days, onValueChange = { days = it.filter { ch -> ch.isDigit() } }, label = { Text("মেয়াদ (দিন)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = maxMembers, onValueChange = { maxMembers = it.filter { ch -> ch.isDigit() } }, label = { Text("সর্বোচ্চ সদস্য") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("বর্ণনা") }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("প্যাকেজ সক্রিয় রাখুন")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(existing?.id, name, cycle, price.toLongOrNull() ?: 0L, days.toLongOrNull() ?: 30L, maxMembers.toLongOrNull() ?: 500L, desc, active)
                }
            }) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordSubscriptionPaymentDialog(
    committee: Committee,
    packages: List<SubscriptionPackage>,
    onDismiss: () -> Unit,
    onRecord: (SubscriptionPackage, Long, String, String, String?) -> Unit
) {
    var selectedPkg by remember { mutableStateOf(packages.firstOrNull { it.id == committee.packageId } ?: packages.firstOrNull()) }
    var amount by remember(selectedPkg) { mutableStateOf((selectedPkg?.priceBdt ?: 500L).toString()) }
    var ref by remember { mutableStateOf("SUB-${(10000..99999).random()}") }
    var method by remember { mutableStateOf("বিকাশ") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("সাবস্ক্রিপশন পেমেন্ট — ${committee.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (packages.isEmpty()) {
                    Text("অনুগ্রহ করে প্রথমে একটি সাবস্ক্রিপশন প্যাকেজ তৈরি করুন।")
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        packages.forEach { p ->
                            FilterChip(
                                selected = selectedPkg?.id == p.id,
                                onClick = { selectedPkg = p; amount = p.priceBdt.toString() },
                                label = { Text("${p.name} (${CurrencyFmt.formatBdt(p.priceBdt)})") }
                            )
                        }
                    }
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() } }, label = { Text("পরিমাণ (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("রেফারেন্স / ট্রানজেকশন নং *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("বিকাশ", "নগদ", "ব্যাংক", "ক্যাশ").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("নোট (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedPkg != null && ref.isNotBlank(),
                onClick = {
                    val pkg = selectedPkg ?: return@Button
                    onRecord(pkg, amount.toLongOrNull() ?: pkg.priceBdt, ref, method, notes.takeIf { it.isNotBlank() })
                }
            ) { Text("পেমেন্ট সংরক্ষণ ও নবায়ন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateAnnouncementDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, AnnouncementPriority) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(AnnouncementPriority.INFO) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন গ্লোবাল ঘোষণা") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnnouncementPriority.entries.forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.bnLabel) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("শিরোনাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("বার্তা *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { if (title.isNotBlank() && msg.isNotBlank()) onSave(title, msg, priority) }) { Text("প্রকাশ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
fun CreateAdDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, List<String>) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var sponsor by remember { mutableStateOf("") }
    var cta by remember { mutableStateOf("বিস্তারিত") }
    var target by remember { mutableStateOf("") }
    var pickedImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var err by remember { mutableStateOf<String?>(null) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val encodedList = uris.mapNotNull { ImageUtils.compressBannerToBase64(context, it) }
            pickedImages = (pickedImages + encodedList).take(8)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন বিজ্ঞাপন ব্যানার (${pickedImages.size} ছবি)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_ad_images_button")
                ) {
                    Icon(AppIcons.AddPhotoAlternate, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("অনেকগুলো ব্যানার ছবি নির্বাচন করুন (স্লাইডার)")
                }

                if (pickedImages.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pickedImages.forEachIndexed { idx, imgB64 ->
                            val bmp = remember(imgB64) { ImageUtils.decodeBase64ToImageBitmap(imgB64) }
                            Box(
                                modifier = Modifier
                                    .size(width = 120.dp, height = 74.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        pickedImages = pickedImages.toMutableList().apply { removeAt(idx) }
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "ছবি বাদ দিন",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("বিজ্ঞাপনের শিরোনাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("বিবরণ") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sponsor,
                    onValueChange = { sponsor = it },
                    label = { Text("স্পন্সরের নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cta,
                    onValueChange = { cta = it },
                    label = { Text("বাটন টেক্সট") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("ফোন বা লিংক (https:// বা মোবাইল)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pickedImages.isEmpty() && (title.isBlank() || sponsor.isBlank())) {
                        err = "ছবি দিন অথবা শিরোনাম ও স্পন্সরের নাম লিখুন"
                        return@Button
                    }
                    onSave(title, subtitle, sponsor, cta, target, pickedImages)
                },
                modifier = Modifier.testTag("save_ad_button")
            ) { Text("যুক্ত করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
