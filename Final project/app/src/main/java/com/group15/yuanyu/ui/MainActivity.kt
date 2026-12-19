package com.group15.yuanyu.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.group15.yuanyu.databinding.ActivityMainBinding
import com.group15.yuanyu.ui.login.LoginActivity
import com.group15.yuanyu.util.applySystemBarPadding

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val loggedIn = FirebaseApp.getApps(this).isNotEmpty() && FirebaseAuth.getInstance().currentUser != null
        if (!loggedIn) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarPadding()

        binding.bottomNav.isItemActiveIndicatorEnabled = false
        val host = supportFragmentManager.findFragmentById(binding.navHost.id) as NavHostFragment
        binding.bottomNav.setupWithNavController(host.navController)
    }
}
