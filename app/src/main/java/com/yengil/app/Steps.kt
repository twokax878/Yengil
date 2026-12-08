package com.yengil.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Telefon qadam sensori (TYPE_STEP_COUNTER). Qadamlar ilova ochiq paytda hisoblanadi. */
object StepTracker : SensorEventListener {
    private var sm: SensorManager? = null
    private var started = false
    private var lastSave = 0L

    fun available(c: Context) =
        c.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null

    fun permitted(c: Context) = Build.VERSION.SDK_INT < 29 ||
        c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    fun start(c: Context) {
        if (started || !available(c) || !permitted(c)) return
        sm = c.getSystemService(SensorManager::class.java)
        sm?.registerListener(this, sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER), SensorManager.SENSOR_DELAY_NORMAL)
        started = true
    }
    fun stop() { sm?.unregisterListener(this); started = false }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    override fun onSensorChanged(e: SensorEvent) = handle(e.values[0], LocalDate.now().toEpochDay())

    fun handle(v: Float, today: Long) {
        val p = Graph.prefs
        val last = p.stepLast
        p.stepLast = v
        if (last < 0) { p.stepDay = today; return }
        val delta = (if (v >= last) v - last else v).toInt()
        if (p.stepDay != today) {
            // kun almashgan: oraliq qadamlar oldingi kunga yoziladi
            val prevDay = p.stepDay; val prev = p.stepToday + delta
            if (prevDay >= 0) Graph.scope.launch { Graph.dao.putSteps(StepEntry(prevDay, prev)) }
            p.stepDay = today; p.stepToday = 0
        } else if (delta > 0) p.stepToday += delta else return
        val now = System.currentTimeMillis()
        if (now - lastSave > 3000) { lastSave = now; save(today) }
    }
    private fun save(day: Long) { val n = Graph.prefs.stepToday; Graph.scope.launch { Graph.dao.putSteps(StepEntry(day, n)) } }

    /** Fon rejimida (alarm orqali) sensorning joriy qiymatini bir marta o'qib, saqlaydi. */
    fun sample(c: Context, done: () -> Unit) {
        if (!available(c) || !permitted(c)) { done(); return }
        val sm = c.getSystemService(SensorManager::class.java)
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        var fin = false
        val l = object : SensorEventListener {
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
            override fun onSensorChanged(e: SensorEvent) {
                if (fin) return; fin = true
                sm.unregisterListener(this)
                handle(e.values[0], LocalDate.now().toEpochDay())
                flush(done)
            }
        }
        sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ if (!fin) { fin = true; sm.unregisterListener(l); done() } }, 8000)
    }

    fun flush(done: () -> Unit = {}) {
        val day = Graph.prefs.stepDay; val n = Graph.prefs.stepToday
        if (day < 0) { done(); return }
        Graph.scope.launch { Graph.dao.putSteps(StepEntry(day, n)); done() }
    }

    /** Qo'lda kiritilgan qadam soni — sensor shu qiymatdan davom etadi. */
    fun setToday(n: Int) {
        val today = LocalDate.now().toEpochDay()
        Graph.prefs.stepDay = today; Graph.prefs.stepToday = n
        Graph.scope.launch { Graph.dao.putSteps(StepEntry(today, n)) }
    }
}
