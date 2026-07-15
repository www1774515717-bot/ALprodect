package com.example.myapplication;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class MagneticRadarActivity extends AppCompatActivity implements SensorEventListener {
    private SensorManager sensorManager;
    private Sensor magneticSensor;
    private MagneticRadarView radarView;
    private TextView tvValue;
    private TextView tvHint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_magnetic_radar);
        radarView = findViewById(R.id.radar_view);
        tvValue = findViewById(R.id.tv_value);
        tvHint = findViewById(R.id.tv_hint);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        magneticSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        if (magneticSensor == null) {
            tvHint.setText("这台设备没有磁力计，雷达无法启动。");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (magneticSensor != null) {
            sensorManager.registerListener(this, magneticSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float x = event.values[0], y = event.values[1], z = event.values[2];
        float strength = (float) Math.sqrt(x * x + y * y + z * z);
        radarView.update(x, y, z);
        tvValue.setText(String.format(java.util.Locale.US, "%.1f μT", strength));
        if (strength > 95f) tvHint.setText("异常磁场！附近可能有磁铁、金属或充电设备。");
        else if (strength > 60f) tvHint.setText("磁场增强，慢慢移动手机寻找源头。");
        else tvHint.setText("磁场平稳，雷达正在扫描周围空间。");
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
