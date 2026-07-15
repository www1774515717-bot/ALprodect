package com.example.myapplication;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.ImageFormat;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.MediaStore;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;

/**
 * 前台服务：后台静默拍照（不打开相机界面），自动保存到系统相册
 * 支持锁屏/熄屏状态下拍照
 */
public class StealthCameraService extends Service {

    private static final String TAG = "StealthCamera";
    private static final String CHANNEL_ID = "stealth_camera_channel";
    private static final int NOTIFY_ID = 3001;
    private static final String WAKE_LOCK_TAG = "StealthCamera:WakeLock";

    private CameraManager cameraManager;
    private CameraDevice cameraDevice;
    private ImageReader imageReader;
    private Handler bgHandler;
    private Handler mainHandler;
    private HandlerThread bgThread;
    private String cameraId;
    private boolean capturing = false;
    private PowerManager.WakeLock wakeLock;
    private Vibrator vibrator;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFY_ID, buildNotification("快捷拍照就绪"));

        mainHandler = new Handler(getMainLooper());
        bgThread = new HandlerThread("CameraBg");
        bgThread.start();
        bgHandler = new Handler(bgThread.getLooper());
        cameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);

        // 预获取 Vibrator（必须主线程）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vm = (VibratorManager) getSystemService(VIBRATOR_MANAGER_SERVICE);
            if (vm != null) vibrator = vm.getDefaultVibrator();
        } else {
            vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        }

        // 预获取 WakeLock
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG);
            wakeLock.setReferenceCounted(false);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if ("CAPTURE".equals(action) && !capturing) {
            capture();
        }
        // START_STICKY：被杀后自动重建，保持常驻
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        releaseWakeLock();
        closeCamera();
        bgThread.quitSafely();
        super.onDestroy();
    }

    // ---- WakeLock ----

    private void acquireWakeLock() {
        if (wakeLock != null && !wakeLock.isHeld()) {
            wakeLock.acquire(10000); // 最长 10 秒，防止忘记释放
        }
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) {
            try {
                wakeLock.release();
            } catch (RuntimeException ignored) {
            }
        }
    }

    // ---- 拍照核心逻辑 ----

    private void capture() {
        capturing = true;
        acquireWakeLock(); // 锁屏/熄屏时保持 CPU 唤醒
        try {
            openCamera();
        } catch (Exception e) {
            Log.e(TAG, "Capture failed", e);
            capturing = false;
            releaseWakeLock();
        }
    }

    @SuppressWarnings("MissingPermission")
    private void openCamera() throws CameraAccessException {
        // 查找后置摄像头
        cameraId = null;
        for (String id : cameraManager.getCameraIdList()) {
            CameraCharacteristics cc = cameraManager.getCameraCharacteristics(id);
            Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
            if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                cameraId = id;
                break;
            }
        }
        if (cameraId == null) {
            String[] ids = cameraManager.getCameraIdList();
            if (ids.length == 0) {
                Log.e(TAG, "No camera found");
                capturing = false;
                releaseWakeLock();
                return;
            }
            cameraId = ids[0];
        }

        cameraManager.openCamera(cameraId, new CameraDevice.StateCallback() {
            @Override
            public void onOpened(CameraDevice device) {
                cameraDevice = device;
                startCapture();
            }

            @Override
            public void onDisconnected(CameraDevice device) {
                device.close();
                cameraDevice = null;
                capturing = false;
                releaseWakeLock();
            }

            @Override
            public void onError(CameraDevice device, int error) {
                Log.e(TAG, "Camera error: " + error);
                device.close();
                cameraDevice = null;
                capturing = false;
                releaseWakeLock();
            }
        }, bgHandler);
    }

    private void startCapture() {
        try {
            CameraCharacteristics cc = cameraManager.getCameraCharacteristics(cameraId);
            android.util.Size[] jpegSizes = cc.get(
                    CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                    .getOutputSizes(ImageFormat.JPEG);
            android.util.Size captureSize = chooseMediumSize(jpegSizes);

            imageReader = ImageReader.newInstance(
                    captureSize.getWidth(), captureSize.getHeight(),
                    ImageFormat.JPEG, 1);
            imageReader.setOnImageAvailableListener(onImageAvailable, bgHandler);

            cameraDevice.createCaptureSession(
                    Collections.singletonList(imageReader.getSurface()),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(CameraCaptureSession session) {
                            try {
                                CaptureRequest.Builder builder = cameraDevice.createCaptureRequest(
                                        CameraDevice.TEMPLATE_STILL_CAPTURE);
                                builder.addTarget(imageReader.getSurface());
                                builder.set(CaptureRequest.CONTROL_MODE,
                                        CaptureRequest.CONTROL_MODE_AUTO);
                                builder.set(CaptureRequest.FLASH_MODE,
                                        CaptureRequest.FLASH_MODE_OFF);
                                builder.set(CaptureRequest.JPEG_ORIENTATION, 90);

                                session.capture(builder.build(), null, bgHandler);
                            } catch (CameraAccessException e) {
                                Log.e(TAG, "Capture request failed", e);
                                finishCapture();
                            }
                        }

                        @Override
                        public void onConfigureFailed(CameraCaptureSession session) {
                            Log.e(TAG, "Session configure failed");
                            finishCapture();
                        }
                    }, bgHandler);
        } catch (Exception e) {
            Log.e(TAG, "startCapture error", e);
            finishCapture();
        }
    }

    private final ImageReader.OnImageAvailableListener onImageAvailable =
            new ImageReader.OnImageAvailableListener() {
                @Override
                public void onImageAvailable(ImageReader reader) {
                    Image image = reader.acquireLatestImage();
                    if (image != null) {
                        saveToGallery(image);
                        image.close();
                    }
                    finishCapture();
                }
            };

    private void saveToGallery(Image image) {
        try {
            Image.Plane plane = image.getPlanes()[0];
            ByteBuffer buffer = plane.getBuffer();
            byte[] data = new byte[buffer.remaining()];
            buffer.get(data);

            String fileName = "IMG_" +
                    new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date())
                    + ".jpg";

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                values.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/QuickCapture");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);

                android.net.Uri uri = getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        os.write(data);
                        os.close();
                    }
                    values.clear();
                    values.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(uri, values, null, null);
                }
            } else {
                File dir = new File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "QuickCapture");
                if (!dir.exists()) dir.mkdirs();
                File file = new File(dir, fileName);
                FileOutputStream fos = new FileOutputStream(file);
                fos.write(data);
                fos.close();
                Intent mediaScan = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
                mediaScan.setData(android.net.Uri.fromFile(file));
                sendBroadcast(mediaScan);
            }

            Log.i(TAG, "Photo saved: " + fileName);
            // 振动反馈：锁屏时无视觉提示，靠振动确认拍照成功
            vibrate();
        } catch (Exception e) {
            Log.e(TAG, "Save failed", e);
        }
    }

    private void finishCapture() {
        closeCamera();
        capturing = false;
        releaseWakeLock();
        // 不再 stopSelf() —— 服务保持常驻，随时待命
    }

    private void closeCamera() {
        if (imageReader != null) {
            imageReader.close();
            imageReader = null;
        }
        if (cameraDevice != null) {
            cameraDevice.close();
            cameraDevice = null;
        }
    }

    // ---- 振动 ----

    private void vibrate() {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        // 必须切换到主线程执行振动
        mainHandler.post(() -> {
            try {
                vibrator.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE));
            } catch (Exception e) {
                Log.e(TAG, "Vibrate failed", e);
            }
        });
    }

    // ---- 辅助方法 ----

    private android.util.Size chooseMediumSize(android.util.Size[] sizes) {
        if (sizes == null || sizes.length == 0) {
            return new android.util.Size(1920, 1080);
        }
        android.util.Size best = sizes[0];
        long targetPixels = 4000000;
        long bestDiff = Long.MAX_VALUE;
        for (android.util.Size s : sizes) {
            long pixels = (long) s.getWidth() * s.getHeight();
            long diff = Math.abs(pixels - targetPixels);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = s;
            }
        }
        return best;
    }

    // ---- 通知 ----

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "快捷拍照", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("后台快捷拍照服务");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String text) {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_IMMUTABLE : 0));

        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("快捷拍照")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }
}
