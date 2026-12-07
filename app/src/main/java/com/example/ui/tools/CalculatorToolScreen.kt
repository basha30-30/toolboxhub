package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.BmiCategory
import com.example.engine.CalculatorEngine
import com.example.engine.ExportHelper
import com.example.engine.PercentageMode
import com.example.model.ToolCatalog
import com.example.model.ToolId
import com.example.ui.components.PrivacyLocalBadge
import com.example.ui.components.StatMetricTile
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.components.ToolSectionCard
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@Composable
fun CalculatorToolScreen(
    toolId: ToolId,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val tool = remember(toolId) { ToolCatalog.findById(toolId) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            ToolScreenTopBar(
                title = tool.title,
                subtitle = tool.category.title,
                accentColor = tool.category.accentColor,
                isDarkTheme = isDarkTheme,
                onBack = onBack,
                onToggleTheme = onToggleTheme,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            ToolContentContainer {
                PrivacyLocalBadge()
                when (toolId) {
                    ToolId.PERCENTAGE_CALCULATOR -> PercentageCalculatorContent(
                        accentColor = tool.category.accentColor,
                        onCopy = { summary ->
                            ExportHelper.copyToClipboard(context, "Percentage Result", summary)
                            scope.launch { snackbarHostState.showSnackbar("Calculation copied.") }
                        },
                    )

                    ToolId.AGE_CALCULATOR -> AgeCalculatorContent(
                        accentColor = tool.category.accentColor,
                        onCopy = { summary ->
                            ExportHelper.copyToClipboard(context, "Age Result", summary)
                            scope.launch { snackbarHostState.showSnackbar("Age breakdown copied.") }
                        },
                    )

                    ToolId.BMI_CALCULATOR -> BmiCalculatorContent(
                        accentColor = tool.category.accentColor,
                        onCopy = { summary ->
                            ExportHelper.copyToClipboard(context, "BMI Result", summary)
                            scope.launch { snackbarHostState.showSnackbar("BMI summary copied.") }
                        },
                    )

                    ToolId.GST_CALCULATOR -> GstCalculatorContent(
                        accentColor = tool.category.accentColor,
                        onCopy = { summary ->
                            ExportHelper.copyToClipboard(context, "GST Breakdown", summary)
                            scope.launch { snackbarHostState.showSnackbar("GST breakdown copied.") }
                        },
                    )

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun PercentageCalculatorContent(
    accentColor: Color,
    onCopy: (String) -> Unit,
) {
    var mode by remember { mutableStateOf(PercentageMode.PERCENT_OF) }
    var valueA by remember { mutableStateOf("20") }
    var valueB by remember { mutableStateOf("250") }

    val computed = remember(mode, valueA, valueB) {
        val aNum = valueA.toDoubleOrNull()
        val bNum = valueB.toDoubleOrNull()
        if (aNum != null && bNum != null) {
            CalculatorEngine.calculatePercentage(mode, aNum, bNum)
        } else null
    }

    ToolSectionCard(title = "Calculation Mode") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            PercentageMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label) },
                )
            }
        }
        val (labelA, labelB) = when (mode) {
            PercentageMode.PERCENT_OF -> "Percentage (%)" to "Of Value"
            PercentageMode.IS_WHAT_PERCENT -> "Part Value (X)" to "Total Value (Y)"
            PercentageMode.PERCENT_CHANGE -> "Starting Value" to "New Value"
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = valueA,
                onValueChange = { valueA = it },
                label = { Text(labelA) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1f)
                    .testTag("percent_input_a"),
            )
            OutlinedTextField(
                value = valueB,
                onValueChange = { valueB = it },
                label = { Text(labelB) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1f)
                    .testTag("percent_input_b"),
            )
        }
    }

    ToolSectionCard(title = "Result") {
        if (computed != null) {
            val (resultVal, explanation) = computed
            val suffix = if (mode == PercentageMode.PERCENT_OF) "" else "%"
            Text(
                text = "${CalculatorEngine.formatNum(resultVal)}$suffix",
                style = MaterialTheme.typography.displaySmall,
                color = accentColor,
                modifier = Modifier.testTag("percent_result_value"),
            )
            Text(
                text = explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { onCopy(explanation) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("percent_copy_button"),
            ) {
                Text("Copy Result")
            }
        } else {
            Text(
                text = "Enter valid numeric values above (divisor cannot be 0).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AgeCalculatorContent(
    accentColor: Color,
    onCopy: (String) -> Unit,
) {
    val today = remember { Calendar.getInstance() }
    var birthYear by remember { mutableStateOf("1998") }
    var birthMonth by remember { mutableStateOf("6") }
    var birthDay by remember { mutableStateOf("15") }

    var targetYear by remember { mutableStateOf(today.get(Calendar.YEAR).toString()) }
    var targetMonth by remember { mutableStateOf((today.get(Calendar.MONTH) + 1).toString()) }
    var targetDay by remember { mutableStateOf(today.get(Calendar.DAY_OF_MONTH).toString()) }

    val ageResult = remember(birthYear, birthMonth, birthDay, targetYear, targetMonth, targetDay) {
        val by = birthYear.toIntOrNull()
        val bm = birthMonth.toIntOrNull()
        val bd = birthDay.toIntOrNull()
        val ty = targetYear.toIntOrNull()
        val tm = targetMonth.toIntOrNull()
        val td = targetDay.toIntOrNull()
        if (by != null && bm != null && bd != null && ty != null && tm != null && td != null) {
            CalculatorEngine.calculateAge(by, bm, bd, ty, tm, td)
        } else {
            Result.failure(IllegalArgumentException("Enter valid numeric dates."))
        }
    }

    ToolSectionCard(title = "Date of Birth") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = birthYear,
                onValueChange = { birthYear = it.filter(Char::isDigit).take(4) },
                label = { Text("Year") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1.2f).testTag("birth_year_input"),
            )
            OutlinedTextField(
                value = birthMonth,
                onValueChange = { birthMonth = it.filter(Char::isDigit).take(2) },
                label = { Text("Month") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = birthDay,
                onValueChange = { birthDay = it.filter(Char::isDigit).take(2) },
                label = { Text("Day") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
        Text("Age At Target Date", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = targetYear,
                onValueChange = { targetYear = it.filter(Char::isDigit).take(4) },
                label = { Text("Year") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1.2f),
            )
            OutlinedTextField(
                value = targetMonth,
                onValueChange = { targetMonth = it.filter(Char::isDigit).take(2) },
                label = { Text("Month") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = targetDay,
                onValueChange = { targetDay = it.filter(Char::isDigit).take(2) },
                label = { Text("Day") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
    }

    ToolSectionCard(title = "Exact Age Breakdown") {
        ageResult.onSuccess { age ->
            Text(
                text = "${age.years} Years, ${age.months} Months, ${age.days} Days",
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor,
                modifier = Modifier.testTag("age_result_value"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricTile("Total Weeks", String.format(Locale.US, "%,d", age.totalWeeks), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatMetricTile("Total Days", String.format(Locale.US, "%,d", age.totalDays), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricTile("Next Birthday", "${age.daysUntilNextBirthday} days", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatMetricTile("Born On", age.birthDayOfWeek, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
            OutlinedButton(
                onClick = {
                    onCopy("Age: ${age.years}y ${age.months}m ${age.days}d (${age.totalDays} total days). Next birthday in ${age.daysUntilNextBirthday} days.")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("age_copy_button"),
            ) {
                Text("Copy Summary")
            }
        }.onFailure { err ->
            Text(
                text = err.localizedMessage ?: "Enter a valid birth date before the target date.",
                style = MaterialTheme.typography.bodySmall,
                color = ErrorRed,
            )
        }
    }
}

@Composable
private fun BmiCalculatorContent(
    accentColor: Color,
    onCopy: (String) -> Unit,
) {
    var isMetric by remember { mutableStateOf(true) }
    var weightKgInput by remember { mutableStateOf("70") }
    var heightCmInput by remember { mutableStateOf("175") }
    var weightLbInput by remember { mutableStateOf("154") }
    var heightFtInput by remember { mutableStateOf("5") }
    var heightInInput by remember { mutableStateOf("9") }

    val bmiResult = remember(isMetric, weightKgInput, heightCmInput, weightLbInput, heightFtInput, heightInInput) {
        if (isMetric) {
            val w = weightKgInput.toDoubleOrNull() ?: return@remember null
            val h = heightCmInput.toDoubleOrNull() ?: return@remember null
            CalculatorEngine.calculateBmi(w, h)
        } else {
            val lb = weightLbInput.toDoubleOrNull() ?: return@remember null
            val ft = heightFtInput.toDoubleOrNull() ?: 0.0
            val inches = heightInInput.toDoubleOrNull() ?: 0.0
            val totalInches = ft * 12.0 + inches
            CalculatorEngine.calculateBmi(lb * 0.45359237, totalInches * 2.54)
        }
    }

    ToolSectionCard(title = "Measurements") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(selected = isMetric, onClick = { isMetric = true }, label = { Text("Metric (kg / cm)") })
            FilterChip(selected = !isMetric, onClick = { isMetric = false }, label = { Text("Imperial (lb / ft)") })
        }

        if (isMetric) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = weightKgInput,
                    onValueChange = { weightKgInput = it },
                    label = { Text("Weight (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("bmi_weight_input"),
                )
                OutlinedTextField(
                    value = heightCmInput,
                    onValueChange = { heightCmInput = it },
                    label = { Text("Height (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("bmi_height_input"),
                )
            }
        } else {
            OutlinedTextField(
                value = weightLbInput,
                onValueChange = { weightLbInput = it },
                label = { Text("Weight (lb)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = heightFtInput,
                    onValueChange = { heightFtInput = it },
                    label = { Text("Feet") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = heightInInput,
                    onValueChange = { heightInInput = it },
                    label = { Text("Inches") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    ToolSectionCard(title = "BMI Result") {
        if (bmiResult != null) {
            val statusColor = when (bmiResult.category) {
                BmiCategory.UNDERWEIGHT -> BrandBlue
                BmiCategory.NORMAL -> SuccessGreen
                BmiCategory.OVERWEIGHT -> WarningAmber
                BmiCategory.OBESE -> ErrorRed
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = String.format(Locale.US, "%.1f", bmiResult.bmi),
                        style = MaterialTheme.typography.displayLarge,
                        color = statusColor,
                        modifier = Modifier.testTag("bmi_result_value"),
                    )
                    Text(
                        text = "${bmiResult.category.label} (${bmiResult.category.rangeHint})",
                        style = MaterialTheme.typography.titleMedium,
                        color = statusColor,
                    )
                }
            }

            // Visual 4-band BMI gauge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(999.dp)),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(Modifier.weight(1f).fillMaxSize().background(BrandBlue))
                Box(Modifier.weight(1.3f).fillMaxSize().background(SuccessGreen))
                Box(Modifier.weight(1f).fillMaxSize().background(WarningAmber))
                Box(Modifier.weight(1.2f).fillMaxSize().background(ErrorRed))
            }

            Text(
                text = "Healthy weight range for your height: ${CalculatorEngine.formatNum(bmiResult.healthyWeightMinKg)} kg – ${CalculatorEngine.formatNum(bmiResult.healthyWeightMaxKg)} kg",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = {
                    onCopy("BMI: ${String.format(Locale.US, "%.1f", bmiResult.bmi)} (${bmiResult.category.label})")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("bmi_copy_button"),
            ) {
                Text("Copy BMI Summary")
            }
        } else {
            Text(
                text = "Enter valid height and weight above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GstCalculatorContent(
    accentColor: Color,
    onCopy: (String) -> Unit,
) {
    var amountInput by remember { mutableStateOf("1000") }
    var rateInput by remember { mutableStateOf("18") }
    var isInclusive by remember { mutableStateOf(false) }

    val result = remember(amountInput, rateInput, isInclusive) {
        val amount = amountInput.toDoubleOrNull() ?: return@remember null
        val rate = rateInput.toDoubleOrNull() ?: return@remember null
        CalculatorEngine.calculateGst(amount, rate, isInclusive)
    }

    ToolSectionCard(title = "GST Parameters") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(
                selected = !isInclusive,
                onClick = { isInclusive = false },
                label = { Text("Add GST (Exclusive)") },
            )
            FilterChip(
                selected = isInclusive,
                onClick = { isInclusive = true },
                label = { Text("Remove GST (Inclusive)") },
            )
        }
        OutlinedTextField(
            value = amountInput,
            onValueChange = { amountInput = it },
            label = { Text(if (isInclusive) "Total Amount (Incl. GST)" else "Base Amount (Excl. GST)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("gst_amount_input"),
        )
        Text("Quick Tax Rate (%)", style = MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf("5", "12", "18", "28").forEach { slab ->
                FilterChip(
                    selected = rateInput == slab,
                    onClick = { rateInput = slab },
                    label = { Text("$slab%") },
                )
            }
        }
        OutlinedTextField(
            value = rateInput,
            onValueChange = { rateInput = it },
            label = { Text("Custom GST Rate (%)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    ToolSectionCard(title = "Tax Breakdown") {
        if (result != null) {
            GstRow("Net Base Amount", CalculatorEngine.formatNum(result.baseAmount))
            GstRow("CGST (${CalculatorEngine.formatNum((rateInput.toDoubleOrNull() ?: 0.0) / 2)}%)", CalculatorEngine.formatNum(result.cgstAmount))
            GstRow("SGST (${CalculatorEngine.formatNum((rateInput.toDoubleOrNull() ?: 0.0) / 2)}%)", CalculatorEngine.formatNum(result.sgstAmount))
            GstRow("Total GST Tax", CalculatorEngine.formatNum(result.gstAmount), highlightColor = accentColor)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            GstRow("Grand Total", CalculatorEngine.formatNum(result.totalAmount), bold = true, highlightColor = MaterialTheme.colorScheme.primary)
            OutlinedButton(
                onClick = {
                    onCopy("Base: ${CalculatorEngine.formatNum(result.baseAmount)}, GST ($rateInput%): ${CalculatorEngine.formatNum(result.gstAmount)}, Total: ${CalculatorEngine.formatNum(result.totalAmount)}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("gst_copy_button"),
            ) {
                Text("Copy Tax Breakdown")
            }
        } else {
            Text(
                text = "Enter a valid non-negative amount and GST percentage.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GstRow(
    label: String,
    value: String,
    bold: Boolean = false,
    highlightColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = highlightColor,
        )
    }
}
