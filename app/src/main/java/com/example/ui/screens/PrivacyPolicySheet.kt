package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicySheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = RiscoIcons.Policy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "قوانین، حریم خصوصی و سلب مسئولیت",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("privacy_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog)
                    )
                }
            }

            PolicySectionCard(
                title = "۱. نگهداری و امنیت اطلاعات",
                body = "اطلاعات سبد سرمایه، معاملات و قوانین شما به‌صورت محلی روی گوشی و در فضای ابری خصوصی مرتبط با حساب ایمیل خودتان ذخیره می‌شود. پین‌کد و تنظیمات اثر انگشت هرگز به سرور ارسال نمی‌شوند."
            )
            PolicySectionCard(
                title = "۲. ورود چنددستگاهی بدون محدودیت",
                body = "می‌توانید با یک حساب ایمیل گوگل به‌صورت هم‌زمان روی چند گوشی یا دستگاه وارد شوید. پس از یک‌بار تأیید هویت، نشست شما روی همان دستگاه ذخیره می‌ماند تا زمانی که خودتان خارج شوید."
            )
            PolicySectionCard(
                title = "۳. سلب مسئولیت مالی",
                body = "ریسکو صرفاً یک ابزار آموزشی، محاسباتی و مدیریت انضباط سرمایه است. تحلیل‌های دستیار هوش مصنوعی و ابزارهای محاسبه، توصیه خرید یا فروش و تضمین سود محسوب نمی‌شوند و مسئولیت نهایی معاملات بر عهده کاربر است."
            )
            PolicySectionCard(
                title = "۴. فعال‌سازی اشتراک تخصصی",
                body = "طرح تخصصی (Pro) خارج از گوگل‌پلی و مستقیماً روی شناسه حساب تأییدشده شما فعال می‌شود. درخواست‌های فعال‌سازی فقط برای بررسی وضعیت اشتراک توسط مالک برنامه قابل مشاهده هستند."
            )
            PolicySectionCard(
                title = "۵. دسترسی‌ها و گزارش خطا",
                body = "برنامه هیچ دسترسی غیرضروری به گالری یا فایل‌ها نمی‌گیرد و انتخاب تصویر چارت از انتخابگر امن سیستم‌عامل انجام می‌شود. گزارش خطاهای فنی فقط روی دستگاه شما ذخیره می‌شود و بدون اجازه ارسال نمی‌شود."
            )

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("privacy_accept_button")
            ) {
                Text("متوجه شدم")
            }
        }
    }
}

@Composable
private fun PolicySectionCard(title: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
