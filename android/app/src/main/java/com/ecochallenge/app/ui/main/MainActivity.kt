package com.ecochallenge.app.ui.main
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ActivityMainBinding
import com.ecochallenge.app.ui.auth.AuthActivity
import com.ecochallenge.app.ui.profile.HomeFragment
import com.ecochallenge.app.ui.challenge.ChallengesFragment
import com.ecochallenge.app.ui.main.LeaderboardFragment
import com.ecochallenge.app.ui.main.TeamsFragment
import com.ecochallenge.app.ui.main.NotificationsFragment
import com.ecochallenge.app.util.TokenStore

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var tokenStore: TokenStore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tokenStore = TokenStore(this)
        if (tokenStore.token() == null) { startActivity(Intent(this, AuthActivity::class.java)); finish(); return }
        binding = ActivityMainBinding.inflate(layoutInflater); setContentView(binding.root)
        if (savedInstanceState == null) replace(HomeFragment())
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> replace(HomeFragment())
                R.id.nav_challenges -> replace(ChallengesFragment())
                R.id.nav_leaderboard -> replace(LeaderboardFragment())
                R.id.nav_teams -> replace(TeamsFragment())
                R.id.nav_notifications -> replace(NotificationsFragment())
            }
            true
        }
    }
    private fun replace(f: Fragment) { supportFragmentManager.beginTransaction().replace(R.id.fragment_container, f).commit() }
    fun logout() { tokenStore.clear(); startActivity(Intent(this, AuthActivity::class.java)); finish() }
}
