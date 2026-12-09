package com.example.beatles.ui.game

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.beatles.MainActivity
import com.example.beatles.R
import com.example.beatles.databinding.ActivityGameBinding
import com.example.beatles.domain.GameUiState
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf

class GameActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGameBinding
    private val vm: GameViewModel by viewModel {
        parametersOf(intent.getLongExtra(EXTRA_PLAYER_ID, -1L))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.gameView.listener = object : GameView.Listener {
            override fun onTouchAt(logicalX: Float, logicalY: Float) = vm.onTouch(logicalX, logicalY)
            override fun onTiltChanged(x: Float, y: Float) = vm.onTiltChanged(x, y)
        }

        binding.restartButton.setOnClickListener { vm.restart() }
        binding.menuButton.setOnClickListener { showMenu(it) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { vm.state.collect(::renderState) }
                launch {
                    vm.bugs.collect { bugs ->
                        binding.gameView.updateState(
                            bugs,
                            vm.bonus.value,
                            vm.state.value is GameUiState.GameOver
                        )
                    }
                }
                launch {
                    vm.bonus.collect { bonus ->
                        binding.gameView.updateState(
                            vm.bugs.value,
                            bonus,
                            vm.state.value is GameUiState.GameOver
                        )
                    }
                }
                launch {
                    vm.bonusActivated.collect {
                        binding.gameView.playBonusSound()
                    }
                }
                launch {
                    vm.bonusEnded.collect {
                        binding.gameView.stopBonusSound()
                    }
                }
                launch {
                    vm.adaptiveFeedback.collect { fb ->
                        if (fb == null) {
                            binding.adaptiveFeedbackText.visibility = View.GONE
                        } else {
                            binding.adaptiveFeedbackText.visibility = View.VISIBLE
                            binding.adaptiveFeedbackText.text = getString(
                                R.string.adaptive_feedback_format,
                                fb.accuracyPercent,
                                fb.scorePerMin,
                                fb.weightedScorePerMin,
                                fb.speedText,
                                fb.speedArrow,
                                fb.maxBugs,
                                fb.bugsArrow,
                                fb.bonusIntervalSec,
                                fb.bonusArrow
                            )
                        }
                    }
                }
                launch {
                    vm.onScreenVisible()
                    try {
                        awaitCancellation()
                    } finally {
                        vm.onScreenHidden()
                    }
                }
            }
        }
    }

    private fun renderState(s: GameUiState) {
        when (s) {
            is GameUiState.Playing -> {
                binding.scoreText.text = getString(R.string.score_format, s.score)
                binding.timerText.text = getString(R.string.timer_format, s.timeLeftSec)
                binding.gameOverLayout.visibility = View.GONE
                binding.gameView.updateState(vm.bugs.value, vm.bonus.value, false)
            }
            is GameUiState.GameOver -> {
                binding.finalScoreText.text = getString(R.string.final_score_format, s.score)
                binding.finalHitsText.text = getString(R.string.final_hits_format, s.hits)
                binding.finalMissesText.text = getString(R.string.final_misses_format, s.misses)
                binding.finalAccuracyText.text = getString(R.string.final_accuracy_format, s.accuracy)
                binding.gameOverLayout.visibility = View.VISIBLE
                binding.gameView.updateState(vm.bugs.value, vm.bonus.value, true)
            }
        }
    }

    private fun showMenu(view: View) {
        val popup = PopupMenu(this, view)
        popup.menuInflater.inflate(R.menu.game_menu, popup.menu)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menu_settings -> openMainTab(3)
                R.id.menu_authors -> openMainTab(2)
                R.id.menu_rules -> openMainTab(1)
                R.id.menu_records -> openMainTab(4)
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
        popup.show()
    }

    private fun openMainTab(position: Int) {
        val intent = Intent(this, MainActivity::class.java)
        intent.putExtra("tab_position", position)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }

    companion object {
        const val EXTRA_PLAYER_ID = "player_id"
    }
}