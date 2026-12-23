package com.ecochallenge.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.ecochallenge.app.R
import com.ecochallenge.app.databinding.ActivityOnboardingBinding
import com.ecochallenge.app.databinding.ItemOnboardingBinding
import com.ecochallenge.app.ui.auth.AuthActivity
import com.ecochallenge.app.ui.repo
import com.ecochallenge.app.ui.widget.ContourDrawable
import com.ecochallenge.app.ui.widget.LeafRingView
import com.ecochallenge.app.ui.widget.TreeRingsView
import com.google.android.material.tabs.TabLayoutMediator

/** Présentation courte, affichée une seule fois avant la connexion. */
class OnboardingActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val pages = Page.values()
        binding.onboardingPager.adapter = PagesAdapter(pages)
        TabLayoutMediator(binding.onboardingDots, binding.onboardingPager) { tab, position ->
            tab.contentDescription = getString(R.string.onboarding_page, position + 1, pages.size)
        }.attach()
        binding.onboardingPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                binding.btnNext.setText(if (position == pages.lastIndex) R.string.onboarding_start else R.string.onboarding_next)
            }
        })
        binding.btnSkip.setOnClickListener { done() }
        binding.btnNext.setOnClickListener {
            val next = binding.onboardingPager.currentItem + 1
            if (next < pages.size) binding.onboardingPager.currentItem = next else done()
        }
    }

    private fun done() {
        repo.prefs.onboardingDone = true
        startActivity(Intent(this, AuthActivity::class.java))
        finish()
    }

    private enum class Page(@StringRes val title: Int, @StringRes val text: Int) {
        ACT(R.string.onboarding_act_title, R.string.onboarding_act_text),
        GROW(R.string.onboarding_grow_title, R.string.onboarding_grow_text),
        MEASURE(R.string.onboarding_measure_title, R.string.onboarding_measure_text)
    }

    private class PagesAdapter(private val pages: Array<Page>) : RecyclerView.Adapter<PagesAdapter.Holder>() {
        class Holder(val binding: ItemOnboardingBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemOnboardingBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = pages.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val page = pages[position]
            val context = holder.itemView.context
            holder.binding.pageTitle.setText(page.title)
            holder.binding.pageText.setText(page.text)
            holder.binding.pageArt.background = ContourDrawable(context, seed = 40L + position * 13)
            holder.binding.pageArt.removeAllViews()
            // Les illustrations réutilisent les vues de l'application, sans aucun chiffre affiché.
            val art: View = when (page) {
                Page.ACT -> ImageView(context).apply {
                    setImageResource(R.drawable.ic_cat_nature)
                    setColorFilter(ContextCompat.getColor(context, R.color.emerald_mint))
                }
                Page.GROW -> LeafRingView(context).apply { setProgress(0.7f) }
                Page.MEASURE -> TreeRingsView(context).apply { count = 9 }
            }
            art.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            val size = (context.resources.displayMetrics.density * if (page == Page.ACT) 132 else 224).toInt()
            holder.binding.pageArt.addView(art, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
        }
    }
}
