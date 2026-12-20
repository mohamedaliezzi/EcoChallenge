package com.ecochallenge.app.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.api.ApiClient
import com.ecochallenge.app.databinding.FragmentSimpleListBinding
import com.ecochallenge.app.util.TokenStore
import kotlinx.coroutines.launch

class LeaderboardFragment : Fragment() {
    private var _b: FragmentSimpleListBinding? = null
    private val b get() = _b!!

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentSimpleListBinding.inflate(i, c, false)
        return b.root
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        b.title.text = "Classement général"
        lifecycleScope.launch {
            try {
                val res = ApiClient.api(TokenStore(requireContext())).leaderboard()
                if (res.isSuccessful) {
                    val list = res.body()!!.mapIndexed { i, e -> "${i + 1}. ${e.full_name} — ${e.points} pts" }
                    b.list.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, list)
                } else {
                    Toast.makeText(requireContext(), "Erreur ${res.code()}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Erreur réseau", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
