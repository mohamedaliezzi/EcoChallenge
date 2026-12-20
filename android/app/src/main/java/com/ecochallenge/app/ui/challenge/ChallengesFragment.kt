package com.ecochallenge.app.ui.challenge
import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.adapter.ChallengeAdapter
import com.ecochallenge.app.api.ApiClient
import com.ecochallenge.app.databinding.FragmentChallengesBinding
import com.ecochallenge.app.model.Challenge
import com.ecochallenge.app.util.TokenStore
import kotlinx.coroutines.launch

class ChallengesFragment : Fragment() {
    private var _b: FragmentChallengesBinding? = null
    private val b get() = _b!!
    private lateinit var adapter: ChallengeAdapter
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _b = FragmentChallengesBinding.inflate(inflater, container, false); return b.root
    }
    override fun onViewCreated(view: View, s: Bundle?) {
        adapter = ChallengeAdapter { startActivity(Intent(requireContext(), ChallengeDetailActivity::class.java).putExtra("challengeId", it.id)) }
        b.recycler.adapter = adapter
        load(null)
        b.btnSearch.setOnClickListener { load(b.etSearch.text.toString().ifBlank { null }) }
    }
    private fun load(q: String?) {
        b.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val res = ApiClient.api(TokenStore(requireContext())).challenges(q = q)
                if (res.isSuccessful && res.body() != null) adapter.submit(res.body()!!)
                else Toast.makeText(requireContext(), "Erreur HTTP ${res.code()}", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(requireContext(), "Erreur réseau", Toast.LENGTH_SHORT).show() }
            finally { b.progress.visibility = View.GONE }
        }
    }
    override fun onDestroyView(){ super.onDestroyView(); _b=null }
}
