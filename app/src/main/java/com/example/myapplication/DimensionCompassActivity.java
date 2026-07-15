package com.example.myapplication;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class DimensionCompassActivity extends AppCompatActivity implements SensorEventListener {
    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private PortalCompassView compassView;
    private TextView tvDirection;
    private TextView tvPortal;
    private final float[] rotationMatrix = new float[9];
    private final float[] orientation = new float[3];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dimension_compass);
        compassView = findViewById(R.id.portal_view);
        tvDirection = findViewById(R.id.tv_direction);
        tvPortal = findViewById(R.id.tv_portal);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rotationSensor == null) tvPortal.setText("这台设备缺少旋转向量传感器，罗盘会沉睡。");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (rotationSensor != null) sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        SensorManager.getOrientation(rotationMatrix, orientation);
        float azimuth = (float) Math.toDegrees(orientation[0]);
        if (azimuth < 0) azimuth += 360f;
        float pitch = (float) Math.toDegrees(orientation[1]);
        float roll = (float) Math.toDegrees(orientation[2]);
        compassView.update(azimuth, pitch, roll);
        tvDirection.setText(Math.round(azimuth) + "° " + directionName(azimuth));
        int portal = (int) ((azimuth + Math.abs(pitch) * 2f + Math.abs(roll)) % 100);
        tvPortal.setText("维度开合度 " + portal + "%，" + (portal > 70 ? "适合打开新路线。" : "适合校准方向。"));
    }

    private String directionName(float a) {
        String[] dirs = {"北", "东北", "东", "东南", "南", "西南", "西", "西北"};
        return dirs[(int) ((a + 22.5f) / 45f) % 8];
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
