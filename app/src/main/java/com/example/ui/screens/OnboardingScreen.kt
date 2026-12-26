package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import com.example.ui.theme.RiscoIcons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R

private data class OnboardingStep(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val highlights: List<String>
)

@Composable
fun OnboardingScreen(
    onComplete: (openBucketsEditor: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = remember {
        listOf(
            OnboardingStep(
                icon = RiscoIcons.ShieldFilled,
                title = "اول امنیت سرمایه، بعد معامله",
                subtitle = "ریسکو کمک می‌کند پول زندگی را از سرمایه پرریسک جدا کنید و با قواعد شفاف تصمیم بگیرید.",
                highlights = listOf(
                    "تفکیک صندوق اضطراری، دارایی امن و سرمایه قابل ریسک",
                    "محاسبه خودکار امتیاز ایمنی سبد (۰ تا ۱۰۰)",
                    "ذخیره‌سازی کاملاً آفلاین و خصوصی روی گوشی شما"
                )
            ),
            OnboardingStep(
                icon = RiscoIcons.CalculateFilled,
                title = "حجم دقیق و بدون حدس‌وگمان",
                subtitle = "قبل از هر ورود، دقیق بدانید چه مقدار خرید کنید تا در صورت خوردن حد ضرر، بیش از برنامه آسیب نبینید.",
                highlights = listOf(
                    "محاسبه کارمزد، اسلیپیج و خروج پله‌ای (TP1/TP2/TP3)",
                    "هشدار اهرم بالا، نسبت R:R پایین و تمرکز روی یک دارایی",
                    "دریافت قیمت لحظه‌ای رمزارزها برای محاسبه سریع"
                )
            ),
            OnboardingStep(
                icon = RiscoIcons.Analytics,
                title = "مهار احساسات و ژورنال حرفه‌ای",
                subtitle = "هر معامله را در سبدهای مجزا ثبت کنید، تاثیر احساسات را بسنجید و با حالت سخت‌گیرانه جلوی ضررهای احساسی را بگیرید.",
                highlights = listOf(
                    "ضریب سود (Profit Factor)، امید ریاضی و افت واقعی",
                    "قفل هوشمند روزانه، قرنطینه ۲۴ ساعته و قفل اثر انگشت",
                    "گزارش PDF فارسی، خروجی اکسل و ویجت صفحه اصلی"
                )
            )
        )
    }

    var currentStep by remember { mutableIntStateOf(0) }
    val isLastStep = currentStep == steps.lastIndex

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with skip button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ریسکو",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = { onComplete(false) },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("رد شدن")
                }
            }

            // Hero + Content
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_slate_blue_1797975020848),
                        contentDescription = "بنر ریسکو",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x551E2D38),
                                        Color(0xD91E2D38)
                                    )
                                )
                            )
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = steps[currentStep].icon,
                                contentDescription = steps[currentStep].title,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                AnimatedContent(
                    targetState = currentStep,
                    label = "onboarding_step_content"
                ) { stepIndex ->
                    val step = steps[stepIndex]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = step.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                step.highlights.forEach { bullet ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom indicator + actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.indices.forEach { idx ->
                        val active = idx == currentStep
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .then(
                                    if (active) Modifier.padding(horizontal = 0.dp)
                                    else Modifier.padding(horizontal = 0.dp)
                                )
                                .size(width = if (active) 28.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                if (isLastStep) {
                    Button(
                        onClick = { onComplete(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("onboarding_finish_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("شروع و تنظیم سبد سرمایه", fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = { onComplete(false) },
                        modifier = Modifier.testTag("onboarding_enter_app_button")
                    ) {
                        Text("ورود مستقیم به برنامه")
                    }
                } else {
                    Button(
                        onClick = { currentStep++ },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("onboarding_next_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("ادامه", fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.size(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
