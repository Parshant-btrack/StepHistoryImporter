package com.example.stephistoryimporter

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var startField: EditText
    private lateinit var endField: EditText
    private lateinit var status: TextView
    private lateinit var importButton: Button
    private val dateFormat = java.time.format.DateTimeFormatter.ISO_LOCAL_DATE
    private val permissions = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getWritePermission(StepsRecord::class)
    )
    private val permissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.containsAll(permissions)) runImport() else showStatus("Steps permission not granted. Please allow Read and Write Steps.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)

        content.addView(TextView(this).apply {
            text = "Step History Importer"
            textSize = 24f
            setTextColor(0xFF123B67.toInt())
        })
        content.addView(TextView(this).apply {
            text = "Creates clearly labelled manual-entry step records in Health Connect. These are synthetic entries, not proof of walking. Google Fit may or may not display them."
            textSize = 14f
            setPadding(0, 12, 0, 20)
        })

        startField = dateInput(LocalDate.now().minusYears(1))
        content.addView(label("Start date"))
        content.addView(startField)
        endField = dateInput(LocalDate.now().minusDays(1))
        content.addView(label("End date"))
        content.addView(endField)
        content.addView(label("Daily step count"))
        val stepsField = EditText(this).apply {
            setText("10000")
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            textSize = 18f
            setPadding(12, 10, 12, 10)
        }
        content.addView(stepsField)

        content.addView(TextView(this).apply {
            text = "Safety: dates that already contain step records are not checked against other apps. Importing can add to existing totals. Use only for testing or clearly marked manual records."
            textSize = 13f
            setPadding(0, 16, 0, 16)
        })

        importButton = Button(this).apply {
            text = "Import to Health Connect"
            setOnClickListener {
                val count = stepsField.text.toString().toLongOrNull()
                if (count == null || count <= 0) {
                    showStatus("Enter a valid positive step count.")
                    return@setOnClickListener
                }
                selectedCount = count
                val start = parseDate(startField.text.toString())
                val end = parseDate(endField.text.toString())
                if (start == null || end == null || end.isBefore(start)) {
                    showStatus("Check the dates. Use YYYY-MM-DD and ensure end date is not before start date.")
                    return@setOnClickListener
                }
                val days = ChronoUnit.DAYS.between(start, end) + 1
                if (days > 366) {
                    showStatus("Please select no more than 366 days at a time.")
                    return@setOnClickListener
                }
                val statusCode = HealthConnectClient.getSdkStatus(this@MainActivity, "com.google.android.apps.healthdata")
                if (statusCode != HealthConnectClient.SDK_AVAILABLE) {
                    showStatus("Health Connect is not available. Install or update Health Connect, then try again.")
                    return@setOnClickListener
                }
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                lifecycleScope.launch {
                    val granted = client.permissionController.getGrantedPermissions()
                    if (granted.containsAll(permissions)) runImport() else permissionLauncher.launch(permissions)
                }
            }
        }
        content.addView(importButton)
        status = TextView(this).apply {
            text = "Ready. Choose dates, then tap Import."
            textSize = 14f
            setPadding(0, 18, 0, 12)
        }
        content.addView(status)
        root.addView(scroll)
        setContentView(root)
    }

    private var selectedCount: Long = 10_000L

    private fun dateInput(initial: LocalDate): EditText {
        val field = EditText(this).apply {
            setText(initial.format(dateFormat))
            isFocusable = false
            isClickable = true
            textSize = 17f
            setPadding(12, 10, 12, 10)
            setOnClickListener {
                DatePickerDialog(this@MainActivity, { _, year, month, day ->
                    setText(LocalDate.of(year, month + 1, day).format(dateFormat))
                }, initial.year, initial.monthValue - 1, initial.dayOfMonth).show()
            }
        }
        return field
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 15f
        setPadding(0, 12, 0, 4)
    }

    private fun parseDate(value: String): LocalDate? = try { LocalDate.parse(value.trim(), dateFormat) } catch (_: Exception) { null }

    private fun showStatus(message: String) {
        if (::status.isInitialized) status.text = message
    }

    private fun runImport() {
        val start = parseDate(startField.text.toString()) ?: return showStatus("Invalid start date.")
        val end = parseDate(endField.text.toString()) ?: return showStatus("Invalid end date.")
        if (end.isBefore(start)) return showStatus("End date must not be before start date.")
        val client = HealthConnectClient.getOrCreate(this)
        importButton.isEnabled = false
        lifecycleScope.launch {
            try {
                val granted = client.permissionController.getGrantedPermissions()
                if (!granted.containsAll(permissions)) {
                    importButton.isEnabled = true
                    permissionLauncher.launch(permissions)
                    return@launch
                }
                var inserted = 0
                val zone = ZoneId.systemDefault()
                var date = start
                while (!date.isAfter(end)) {
                    val startTime = date.atTime(12, 0).atZone(zone).toInstant()
                    val endTime = date.atTime(12, 1).atZone(zone).toInstant()
                    val offsetStart: ZoneOffset = zone.rules.getOffset(startTime)
                    val offsetEnd: ZoneOffset = zone.rules.getOffset(endTime)
                    val record = StepsRecord(
                        count = selectedCount,
                        startTime = startTime,
                        endTime = endTime,
                        startZoneOffset = offsetStart,
                        endZoneOffset = offsetEnd,
                        metadata = Metadata.manualEntry(
                            clientRecordId = "step-history-import-${date}",
                            clientRecordVersion = 1L,
                            device = Device(type = Device.TYPE_PHONE, manufacturer = "Manual entry", model = "Step History Importer")
                        )
                    )
                    client.insertRecords(listOf(record))
                    inserted++
                    showStatus("Imported $inserted day(s)…")
                    date = date.plusDays(1)
                }
                showStatus("Finished: inserted $inserted manual-entry day record(s). Check Health Connect first, then Google Fit. Existing records from other apps were not checked; totals may overlap.")
            } catch (e: Exception) {
                showStatus("Import stopped: ${e.message ?: e.javaClass.simpleName}")
            } finally {
                importButton.isEnabled = true
            }
        }
    }
}
