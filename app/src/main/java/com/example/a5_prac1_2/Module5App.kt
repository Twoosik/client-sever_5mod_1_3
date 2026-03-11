package com.example.a5_prac1_2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun Module5App() {
    var currentTask by remember { mutableIntStateOf(1) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Text(
            text = "Модуль 5. Практические задания",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = { currentTask = 1 }) { Text("1") }
            Button(onClick = { currentTask = 2 }) { Text("2") }
            Button(onClick = { currentTask = 3 }) { Text("3") }
        }

        Surface(modifier = Modifier.fillMaxSize()) {
            when (currentTask) {
                1 -> DiaryApp()
                2 -> PhotoGalleryApp()
                3 -> PhotoExportGalleryApp()
            }
        }
    }
}