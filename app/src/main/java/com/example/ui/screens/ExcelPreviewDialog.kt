package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.excel.ExcelImportParser
import com.example.domain.excel.ParsedExcelCourseRow
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.ui.viewmodel.ExcelImportUiState

@Composable
fun ExcelImportPreviewDialog(
    previewState: ExcelImportUiState,
    usePersianDigits: Boolean,
    onToggleSelected: (Int) -> Unit,
    onUpdateRow: (Int, ParsedExcelCourseRow) -> Unit,
    onAddRow: (ParsedExcelCourseRow) -> Unit = {},
    onRemoveRow: (Int) -> Unit,
    onToggleUpdateDuplicates: (Boolean) -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var addingNewRow by remember { mutableStateOf(false) }

    val selectedRows = previewState.rows.filter { it.isSelected && it.isValidForImport }
    val selectedCredits = selectedRows.sumOf { it.credits }
    val hasChartDuplicates = previewState.rows.any { it.isDuplicateInChart }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("excel_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "پیش‌نمایش ورود از ${previewState.sourceType.badgeFa}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { addingNewRow = true },
                        modifier = Modifier.testTag("preview_add_row_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("افزودن ردیف")
                    }
                }

                // Detected summary box
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "منبع و ستون‌ها: ${previewState.detectedColumnsSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "انتخاب‌شده: ${DigitFormatter.formatNumber(selectedRows.size, usePersianDigits)} از ${DigitFormatter.formatNumber(previewState.rows.size, usePersianDigits)} درس",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "جمع واحد: ${DigitFormatter.formatNumber(selectedCredits, usePersianDigits)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (previewState.rejectedInvalidCount > 0 || previewState.skippedHeaderOrEmptyCount > 0) {
                            Text(
                                text = "ردیف‌های خالی/تیتر نادیده‌گرفته شده: ${DigitFormatter.formatNumber(previewState.skippedHeaderOrEmptyCount, usePersianDigits)} • ردیف‌های نامعتبر مسدودشده: ${DigitFormatter.formatNumber(previewState.rejectedInvalidCount, usePersianDigits)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (hasChartDuplicates) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "به‌روزرسانی دروس تکراری موجود در چارت",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = previewState.updateExistingDuplicates,
                                onCheckedChange = onToggleUpdateDuplicates
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(previewState.rows) { idx, row ->
                        PreviewCourseRowCard(
                            row = row,
                            usePersianDigits = usePersianDigits,
                            onToggle = { onToggleSelected(idx) },
                            onEdit = { editingIndex = idx },
                            onDelete = { onRemoveRow(idx) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = onConfirmImport,
                        enabled = selectedRows.isNotEmpty(),
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("confirm_excel_import_button")
                    ) {
                        Text("ثبت ${DigitFormatter.formatNumber(selectedRows.size, usePersianDigits)} درس در چارت")
                    }
                }
            }
        }
    }

    editingIndex?.let { idx ->
        val rowToEdit = previewState.rows.getOrNull(idx)
        if (rowToEdit != null) {
            EditExcelRowDialog(
                row = rowToEdit,
                isNewRow = false,
                usePersianDigits = usePersianDigits,
                onSave = { updated ->
                    onUpdateRow(idx, updated)
                    editingIndex = null
                },
                onDismiss = { editingIndex = null }
            )
        } else {
            editingIndex = null
        }
    }

    if (addingNewRow) {
        EditExcelRowDialog(
            row = ParsedExcelCourseRow(
                rowIndex = previewState.rows.size + 1,
                courseCode = "",
                name = "",
                type = CourseType.SPECIALIZED,
                credits = 2,
                termNumber = 1,
                status = CourseStatus.NOT_TAKEN,
                grade = null,
                professor = "",
                notes = "",
                isSelected = true
            ),
            isNewRow = true,
            usePersianDigits = usePersianDigits,
            onSave = { newRow ->
                onAddRow(newRow)
                addingNewRow = false
            },
            onDismiss = { addingNewRow = false }
        )
    }
}

@Composable
private fun PreviewCourseRowCard(
    row: ParsedExcelCourseRow,
    usePersianDigits: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !row.isValidForImport -> MaterialTheme.colorScheme.error
                row.isDuplicateInFile || row.isDuplicateInChart -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = row.isSelected,
                onCheckedChange = { onToggle() },
                enabled = row.isValidForImport
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val codePart = if (row.courseCode.isNotBlank()) {
                    "کد ${DigitFormatter.formatDigits(row.courseCode, usePersianDigits)} • "
                } else ""
                val gradePart = row.grade?.let { " • نمره ${DigitFormatter.formatGpa(it, usePersianDigits)}" } ?: ""
                Text(
                    text = "$codePart${row.type.titleFa} • ${DigitFormatter.formatNumber(row.credits, usePersianDigits)} واحد • ترم ${DigitFormatter.formatNumber(row.termNumber, usePersianDigits)}$gradePart",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val tagText = when {
                    !row.isValidForImport -> "نام درس یا مقادیر نامعتبر است (نیاز به ویرایش)"
                    row.isDuplicateInFile -> "تکراری در فایل اکسل"
                    row.isDuplicateInChart -> "موجود در چارت (تکراری)"
                    row.warningMessage != null -> row.warningMessage
                    else -> null
                }
                if (tagText != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (!row.isValidForImport) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = tagText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!row.isValidForImport) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "ویرایش ردیف اکسل",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "حذف ردیف اکسل",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditExcelRowDialog(
    row: ParsedExcelCourseRow,
    isNewRow: Boolean = false,
    usePersianDigits: Boolean,
    onSave: (ParsedExcelCourseRow) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(row.name) }
    var code by remember { mutableStateOf(row.courseCode) }
    var creditsText by remember { mutableStateOf(row.credits.toString()) }
    var gradeText by remember { mutableStateOf(row.grade?.toString() ?: "") }
    var selectedType by remember { mutableStateOf(row.type) }
    var selectedTerm by remember { mutableIntStateOf(row.termNumber) }
    var selectedStatus by remember { mutableStateOf(row.status) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNewRow) "افزودن ردیف در پیش‌نمایش" else "ویرایش درس پیش‌نمایش") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("نام درس *") },
                    singleLine = true,
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("کد درس") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = creditsText,
                        onValueChange = { creditsText = it },
                        label = { Text("واحد (۱ تا ۶)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = gradeText,
                    onValueChange = { gradeText = it },
                    label = { Text("نمره (خالی یا ۰ تا ۲۰)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("نوع درس", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CourseType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.titleFa) }
                        )
                    }
                }
                Text("ترم", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val termOptions = listOf(1, 2, 3, 4, 5, 6, 7)
                    termOptions.forEach { term ->
                        val labelText = when (term) {
                            5 -> "ترم ${DigitFormatter.formatNumber(5, usePersianDigits)} (سنوات)"
                            6 -> "ترم ${DigitFormatter.formatNumber(6, usePersianDigits)} (سنوات)"
                            7 -> "ترم تابستان"
                            else -> "ترم ${DigitFormatter.formatNumber(term, usePersianDigits)}"
                        }
                        FilterChip(
                            selected = selectedTerm == term,
                            onClick = { selectedTerm = term },
                            label = { Text(labelText) }
                        )
                    }
                }
                Text("وضعیت درس", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CourseStatus.entries.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.titleFa) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty() || ExcelImportParser.isForbiddenCourseName(trimmed)) {
                        errorMsg = "نام درس معتبر نیست و نمی‌تواند عنوان نوع درس باشد"
                        return@Button
                    }
                    val credits = DigitFormatter.normalizeToEnglishDigits(creditsText).toIntOrNull()
                    if (credits == null || credits !in 1..6) {
                        errorMsg = "تعداد واحد باید عددی بین ۱ تا ۶ باشد"
                        return@Button
                    }
                    val normGrade = DigitFormatter.normalizeToEnglishDigits(gradeText.trim())
                    val grade = if (normGrade.isEmpty()) null else normGrade.toDoubleOrNull()
                    if (normGrade.isNotEmpty() && (grade == null || !AcademicCalculator.isValidGrade(grade))) {
                        errorMsg = "نمره باید بین ۰ تا ۲۰ باشد"
                        return@Button
                    }
                    val finalStatus = if (grade != null) {
                        AcademicCalculator.deriveStatusFromGrade(grade, selectedStatus)
                    } else {
                        selectedStatus
                    }
                    onSave(
                        row.copy(
                            name = trimmed,
                            courseCode = code.trim(),
                            credits = credits,
                            termNumber = selectedTerm,
                            type = selectedType,
                            grade = grade,
                            status = finalStatus,
                            warningMessage = null,
                            isSelected = true
                        )
                    )
                }
            ) {
                Text("اعمال تغییر")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun ExcelErrorDialog(
    message: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("فایل انتخاب‌شده قابل پردازش نیست") },
        text = { Text(message) },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("متوجه شدم")
            }
        }
    )
}
