package com.example.beatles.ui.main.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.SeekBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.beatles.R
import com.example.beatles.data.repository.GameSettingsRepository
import com.example.beatles.databinding.FragmentSettingsBinding
import com.example.beatles.domain.DifficultyPreset
import org.koin.android.ext.android.inject

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val settingsRepo: GameSettingsRepository by inject()
    private var isUpdatingUi = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val presetLabels = DifficultyPreset.values().map { it.label }
        val spinnerAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, presetLabels)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.settingsPresetSpinner.adapter = spinnerAdapter

        binding.settingsPresetSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (isUpdatingUi) return
                if (settingsRepo.snapshot().presetIndex != position) {
                    settingsRepo.setPreset(position)
                }
                isUpdatingUi = true
                updateSeekBarsFromSettings()
                toggleSeekBarsEnabled(position == 5)
                isUpdatingUi = false
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        setupSeekBars()

        isUpdatingUi = true
        binding.settingsPresetSpinner.setSelection(settingsRepo.snapshot().presetIndex)
        updateSeekBarsFromSettings()
        toggleSeekBarsEnabled(settingsRepo.snapshot().presetIndex == 5)
        isUpdatingUi = false
    }

    private fun updateSeekBarsFromSettings() {
        val s = settingsRepo.snapshot()
        binding.speedSeekBar.progress = s.speed - 1
        binding.maxBugsSeekBar.progress = s.maxBugs - 1
        binding.bonusIntervalSeekBar.progress = s.bonusIntervalSec - 1
        binding.roundDurationSeekBar.progress = s.roundDurationMin - 1
    }

    private fun toggleSeekBarsEnabled(enabled: Boolean) {
        binding.speedSeekBar.isEnabled = enabled
        binding.maxBugsSeekBar.isEnabled = enabled
        binding.roundDurationSeekBar.isEnabled = enabled
        binding.bonusIntervalSeekBar.isEnabled = enabled
    }

    private fun setupSeekBars() {
        setupSeekBar(binding.speedSeekBar, binding.speedLabel, R.string.settings_speed_format) { p ->
            if (!isUpdatingUi && binding.speedSeekBar.isEnabled) settingsRepo.setSpeed(p + 1)
            p + 1
        }
        setupSeekBar(binding.maxBugsSeekBar, binding.maxBugsLabel, R.string.settings_max_bugs_format) { p ->
            if (!isUpdatingUi && binding.maxBugsSeekBar.isEnabled) settingsRepo.setMaxBugs(p + 1)
            p + 1
        }
        setupSeekBar(binding.roundDurationSeekBar, binding.roundDurationLabel, R.string.settings_round_duration_format) { p ->
            if (!isUpdatingUi && binding.roundDurationSeekBar.isEnabled) settingsRepo.setRoundDuration(p + 1)
            p + 1
        }
        setupSeekBar(binding.bonusIntervalSeekBar, binding.bonusIntervalLabel, R.string.settings_bonus_interval_format) { p ->
            if (!isUpdatingUi && binding.bonusIntervalSeekBar.isEnabled) settingsRepo.setBonusInterval(p + 1)
            p + 1
        }
    }

    private fun setupSeekBar(seekBar: SeekBar, label: TextView, formatResId: Int, valueMapper: (Int) -> Int) {
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                label.text = getString(formatResId, valueMapper(progress))
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        label.text = getString(formatResId, valueMapper(seekBar.progress))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}