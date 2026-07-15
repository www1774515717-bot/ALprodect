package com.example.myapplication;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class CustomIconActivity extends AppCompatActivity {

    private static final int ICON_SIZE = 432;

    private ImageView ivPreview;
    private TextView tvHint;
    private EditText etName;
    private Bitmap iconBitmap;

    private final ActivityResultLauncher<String> imagePicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    loadSelectedImage(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_custom_icon);

        ivPreview = findViewById(R.id.iv_preview);
        tvHint = findViewById(R.id.tv_hint);
        etName = findViewById(R.id.et_shortcut_name);
        Button btnPick = findViewById(R.id.btn_pick_image);
        Button btnCreate = findViewById(R.id.btn_create_shortcut);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnPick.setOnClickListener(v -> imagePicker.launch("image/*"));
        btnCreate.setOnClickListener(v -> createShortcut());

        iconBitmap = makeDefaultIcon();
        ivPreview.setImageBitmap(iconBitmap);
    }

    private void loadSelectedImage(Uri uri) {
        try {
            ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
            Bitmap original = ImageDecoder.decodeBitmap(source,
                    (decoder, info, src) -> decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE));
            iconBitmap = makeIconBitmap(original);
            ivPreview.setImageBitmap(iconBitmap);
            tvHint.setText("图片已选好，可以添加到桌面。");
        } catch (Exception e) {
            Toast.makeText(this, "图片读取失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void createShortcut() {
        ShortcutManager shortcutManager = getSystemService(ShortcutManager.class);
        if (shortcutManager == null || !shortcutManager.isRequestPinShortcutSupported()) {
            Toast.makeText(this, "当前桌面不支持自动添加自定义图标", Toast.LENGTH_LONG).show();
            return;
        }

        String name = etName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) {
            name = getString(R.string.app_name);
        }

        Intent launchIntent = new Intent(this, MainActivity.class);
        launchIntent.setAction(Intent.ACTION_MAIN);
        launchIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);

        ShortcutInfo shortcut = new ShortcutInfo.Builder(this, "custom_icon_" + System.currentTimeMillis())
                .setShortLabel(name)
                .setLongLabel(name)
                .setIcon(Icon.createWithAdaptiveBitmap(iconBitmap))
                .setIntent(launchIntent)
                .build();

        PendingIntent callback = PendingIntent.getBroadcast(
                this,
                0,
                new Intent(this, ShortcutPinnedReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        shortcutManager.requestPinShortcut(shortcut, callback.getIntentSender());
        Toast.makeText(this, "请在桌面确认添加自定义图标", Toast.LENGTH_LONG).show();
    }

    private Bitmap makeIconBitmap(Bitmap source) {
        Bitmap output = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float scale = Math.max((float) ICON_SIZE / source.getWidth(), (float) ICON_SIZE / source.getHeight());
        int scaledW = Math.round(source.getWidth() * scale);
        int scaledH = Math.round(source.getHeight() * scale);
        Bitmap scaled = Bitmap.createScaledBitmap(source, scaledW, scaledH, true);
        int left = (scaledW - ICON_SIZE) / 2;
        int top = (scaledH - ICON_SIZE) / 2;

        Rect src = new Rect(left, top, left + ICON_SIZE, top + ICON_SIZE);
        RectF dst = new RectF(0, 0, ICON_SIZE, ICON_SIZE);
        canvas.drawRoundRect(dst, ICON_SIZE * 0.22f, ICON_SIZE * 0.22f, paint);
        paint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(scaled, src, dst, paint);
        paint.setXfermode(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(10f);
        paint.setColor(0x66FFFFFF);
        canvas.drawRoundRect(new RectF(5, 5, ICON_SIZE - 5, ICON_SIZE - 5),
                ICON_SIZE * 0.22f, ICON_SIZE * 0.22f, paint);

        return output;
    }

    private Bitmap makeDefaultIcon() {
        return makeIconBitmap(BitmapFactory.decodeResource(getResources(), R.mipmap.ic_launcher));
    }
}
