package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.SupabaseClientProvider
import com.example.presentation.navigation.MadarAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SupabaseClientProvider.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            MadarAppRoot()
        }
    }
}
