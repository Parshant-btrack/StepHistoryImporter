
package com.example.stephistoryimporter

import android.os.Bundle
import android.widget.TextView
import androidx.activity.ComponentActivity

class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(TextView(this).apply {
            text = """
                Step History Importer

                This app requests permission to read and
                write step records in Health Connect.

                Step records are created as manual entries.
                The app does not verify actual walking activity.

                Data is stored in Health Connect on your device.
            """.trimIndent()
            textSize = 18f
            setPadding(32, 32, 32, 32)
        })
    }
}
