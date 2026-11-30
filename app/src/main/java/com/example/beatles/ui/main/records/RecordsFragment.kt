package com.example.beatles.ui.main.records

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.beatles.domain.DifficultyPreset
import com.example.beatles.R
import com.example.beatles.data.repository.GameSessionRepository
import com.example.beatles.databinding.FragmentRecordsBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import org.koin.android.ext.android.inject

class RecordsFragment : Fragment() {

    private var _binding: FragmentRecordsBinding? = null
    private val binding get() = _binding!!
    private val sessionRepo: GameSessionRepository by inject()
    private lateinit var adapter: RecordsAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRecordsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = RecordsAdapter()
        binding.recordsRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recordsRecycler.adapter = adapter

        val filterOptions = mutableListOf(getString(R.string.filter_all))
        DifficultyPreset.values().forEach { filterOptions.add(it.label) }

        val spinnerAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, filterOptions)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.filterSpinner.adapter = spinnerAdapter

        binding.filterSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                loadRecords(position)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private var loadJob: Job? = null

    private fun loadRecords(filterPosition: Int) {
        loadJob?.cancel()
        val flow = if (filterPosition == 0) {
            sessionRepo.observeAll()
        } else {
            sessionRepo.observeByDifficulty(filterPosition - 1)
        }

        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            flow.collectLatest { records ->
                adapter.submitList(records)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}