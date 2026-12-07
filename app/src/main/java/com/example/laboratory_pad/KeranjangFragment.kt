package com.example.laboratory_pad

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.laboratory_pad.core.common.Resource
import com.example.laboratory_pad.core.network.CartData
import com.example.laboratory_pad.databinding.FragmentKeranjangBinding
import com.example.laboratory_pad.databinding.ItemCartBinding
import kotlinx.coroutines.launch

class KeranjangFragment : Fragment() {

    private var _binding: FragmentKeranjangBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKeranjangBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnKatalog.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_BARANG)
        }

        binding.btnAjukanPeminjaman.setOnClickListener {
            startActivity(Intent(requireContext(), FormPeminjamanActivity::class.java))
        }

        binding.cardKategoriMikroskop.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_BARANG)
        }

        binding.cardKategoriMikropipet.setOnClickListener {
            (activity as? MainActivity)?.switchTab(MainActivity.TAB_BARANG)
        }
    }

    override fun onResume() {
        super.onResume()
        loadCart()
    }

    private fun loadCart() {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.getCart()) {
                is Resource.Success -> renderCart(res.data)
                is Resource.Error -> {
                    context?.let {
                        Toast.makeText(it, res.message, Toast.LENGTH_SHORT).show()
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    private fun renderCart(cart: CartData) {
        binding.tvBadgeItemCount.text = "${cart.totalJenis} Alat"
        if (cart.items.isEmpty()) {
            binding.cardEmptyState.visibility = View.VISIBLE
            binding.layoutCartContent.visibility = View.GONE
            return
        }

        binding.cardEmptyState.visibility = View.GONE
        binding.layoutCartContent.visibility = View.VISIBLE
        binding.layoutCartItems.removeAllViews()

        val inflater = LayoutInflater.from(requireContext())
        cart.items.forEach { cartItem ->
            val row = ItemCartBinding.inflate(inflater, binding.layoutCartItems, false)
            val labItem = cartItem.labItem
            row.tvCartItemName.text = labItem?.nama ?: "Alat #${cartItem.labItemId}"
            val stok = labItem?.stokTersedia ?: 0
            val labName = labItem?.laboratorium ?: "Laboratorium"
            row.tvCartItemLab.text = "$labName • Tersedia: $stok"
            row.tvCartQty.text = cartItem.jumlah.toString()

            val canIncrement = stok > 0 && cartItem.jumlah < stok
            row.btnCartPlus.isEnabled = canIncrement
            row.btnCartPlus.alpha = if (canIncrement) 1f else 0.35f

            row.btnCartMinus.setOnClickListener {
                if (cartItem.jumlah > 1) {
                    updateQuantity(cartItem.id, cartItem.jumlah - 1)
                } else {
                    removeItem(cartItem.id)
                }
            }
            row.btnCartPlus.setOnClickListener {
                if (canIncrement) {
                    updateQuantity(cartItem.id, cartItem.jumlah + 1)
                }
            }
            row.btnCartDelete.setOnClickListener {
                removeItem(cartItem.id)
            }

            binding.layoutCartItems.addView(row.root)
        }
    }

    private fun updateQuantity(cartItemId: Long, newQty: Int) {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.updateCartItem(cartItemId, newQty)) {
                is Resource.Success -> loadCart()
                is Resource.Error -> Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    private fun removeItem(cartItemId: Long) {
        val repo = (requireActivity().application as LaboratoryPadApp).container.labApiRepository
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = repo.removeCartItem(cartItemId)) {
                is Resource.Success -> loadCart()
                is Resource.Error -> Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show()
                is Resource.Loading -> Unit
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
