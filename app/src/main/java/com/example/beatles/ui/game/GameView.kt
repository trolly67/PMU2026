package com.example.beatles.ui.game

import android.content.Context
import android.graphics.*
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.example.beatles.R
import com.example.beatles.domain.Bonus
import com.example.beatles.domain.Bug
import com.example.beatles.domain.BugType
import com.example.beatles.util.calculateInSampleSize

class GameView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback, Runnable, SensorEventListener {

    interface Listener {
        fun onTouchAt(logicalX: Float, logicalY: Float)
        fun onTiltChanged(x: Float, y: Float)
    }

    var listener: Listener? = null
    private var thread: Thread? = null
    @Volatile private var isRunning = false

    @Volatile private var currentBugs: List<Bug> = emptyList()
    @Volatile private var currentBonus: Bonus? = null
    @Volatile private var isGameOver = false

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(1)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private var screamSoundId = 0
    private var screamStreamId = 0
    private var screamLoaded = false
    private var screamWanted = false

    private val paint = Paint()
    private val scaledBitmaps = mutableMapOf<Long, Bitmap>()

    init {
        holder.addCallback(this)
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && sampleId == screamSoundId) {
                screamLoaded = true
                if (screamWanted) startScream()
            }
        }
        screamSoundId = soundPool.load(context, R.raw.bugs_scream, 1)
    }

    fun updateState(bugs: List<Bug>, bonus: Bonus?, gameOver: Boolean) {
        this.currentBugs = bugs
        this.currentBonus = bonus
        this.isGameOver = gameOver
    }

    fun playBonusSound() {
        screamWanted = true
        if (screamLoaded) startScream()
    }

    fun stopBonusSound() {
        screamWanted = false
        stopScream()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        isRunning = true
        accelerometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        thread = Thread(this).also { it.start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        scaledBitmaps.clear()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isRunning = false
        sensorManager.unregisterListener(this)
        stopScream()
        thread?.join()
        thread = null
        scaledBitmaps.values.forEach { it.recycle() }
        scaledBitmaps.clear()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopScream()
        soundPool.release()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            listener?.onTiltChanged(
                event.values[0] / SensorManager.GRAVITY_EARTH,
                event.values[1] / SensorManager.GRAVITY_EARTH
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun run() {
        while (isRunning) {
            val canvas = holder.lockCanvas() ?: continue
            try {
                canvas.drawColor(Color.WHITE)
                if (width == 0 || height == 0) continue

                val w = width.toFloat()
                val h = height.toFloat()
                val minSide = minOf(w, h)

                for (bug in currentBugs) {
                    val px = (bug.size * minSide).toInt().coerceAtLeast(1)
                    val bmp = getScaledBitmap(imageResFor(bug), px)
                    canvas.drawBitmap(bmp, bug.x * w, bug.y * h, paint)
                }

                currentBonus?.let { b ->
                    val px = (b.size * minSide).toInt().coerceAtLeast(1)
                    val bmp = getScaledBitmap(R.drawable.bonus, px)
                    canvas.drawBitmap(bmp, b.x * w, b.y * h, paint)
                }
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }

            try { Thread.sleep(16) } catch (e: InterruptedException) { break }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN && !isGameOver) {
            val w = width.toFloat().takeIf { it > 0f } ?: return true
            val h = height.toFloat().takeIf { it > 0f } ?: return true
            listener?.onTouchAt(event.x / w, event.y / h)
            return true
        }
        return super.onTouchEvent(event)
    }

    private fun startScream() {
        if (!screamLoaded || !screamWanted) return
        stopScream()
        screamStreamId = soundPool.play(screamSoundId, 1f, 1f, 1, -1, 1f)
    }

    private fun stopScream() {
        val streamId = screamStreamId
        if (streamId != 0) {
            screamStreamId = 0
            soundPool.setLoop(streamId, 0)
            soundPool.pause(streamId)
            soundPool.stop(streamId)
        }
    }

    private fun imageResFor(bug: Bug): Int = when {
        bug.isGolden -> R.drawable.golden_bug
        bug.type == BugType.FAST -> R.drawable.bug2
        bug.type == BugType.RARE -> R.drawable.bug3
        else -> R.drawable.bug1
    }

    private fun getScaledBitmap(resId: Int, size: Int): Bitmap {
        val key = (resId.toLong() shl 32) or (size.toLong() and 0xFFFFFFFFL)
        scaledBitmaps[key]?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, resId, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, size)
        }
        val decoded = BitmapFactory.decodeResource(resources, resId, opts)
        val scaled = when {
            decoded == null -> Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            decoded.width == size && decoded.height == size -> decoded
            else -> Bitmap.createScaledBitmap(decoded, size, size, true).also { decoded.recycle() }
        }
        scaledBitmaps[key] = scaled
        return scaled
    }
}