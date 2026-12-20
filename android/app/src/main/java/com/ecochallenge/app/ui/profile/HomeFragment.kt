package com.ecochallenge.app.ui.profile
import android.content.Intent
import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ecochallenge.app.api.ApiClient
import com.ecochallenge.app.databinding.FragmentHomeBinding
import com.ecochallenge.app.ui.auth.AuthActivity
import com.ecochallenge.app.ui.main.MainActivity
import com.ecochallenge.app.util.TokenStore
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {
    private var _b: FragmentHomeBinding? = null
    private val b get() = _b!!
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentHomeBinding.inflate(inflater, container, false); return b.root
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ts = TokenStore(requireContext())
        lifecycleScope.launch {
            try {
                val res = ApiClient.api(ts).me()
                if (res.isSuccessful && res.body() != null) {
                    val u = res.body()!!
                    b.tvName.text = "Bonjour, ${u.fullName}"
                    b.tvPoints.text = "${u.totalPoints} pts"
                    b.tvEmail.text = u.email
                } else if (res.code() == 401) {
                    ts.clear(); startActivity(Intent(requireContext(), AuthActivity::class.java)); requireActivity().finish()
                }
            } catch (e: Exception) { b.tvName.text = "Erreur de connexion au serveur" }
        }
        b.btnLogout.setOnClickListener { (requireActivity() as MainActivity).logout() }
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
