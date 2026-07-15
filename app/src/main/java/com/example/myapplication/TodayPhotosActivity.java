package com.example.myapplication;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TodayPhotosActivity extends AppCompatActivity {

    private RecyclerView rvPhotos;
    private View layoutLoading;
    private View layoutEmpty;
    private TextView tvCount;
    private TextView tvLoading;
    private final List<Uri> photoUris = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private PhotoAdapter adapter;

    private ActivityResultLauncher<String> permLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_today_photos);

        rvPhotos      = findViewById(R.id.rv_photos);
        layoutLoading = findViewById(R.id.layout_loading);
        layoutEmpty   = findViewById(R.id.layout_empty);
        tvCount       = findViewById(R.id.tv_count);
        tvLoading     = findViewById(R.id.tv_loading);
        TextView tvBack = findViewById(R.id.tv_back);

        tvBack.setOnClickListener(v -> finish());

        // 3 列网格
        rvPhotos.setLayoutManager(new GridLayoutManager(this, 3));
        adapter = new PhotoAdapter();
        rvPhotos.setAdapter(adapter);

        // 权限请求
        permLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        loadTodayPhotos();
                    } else {
                        Toast.makeText(this, "需要相册权限才能查看今日照片", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });

        checkPermissionAndLoad();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void checkPermissionAndLoad() {
        String perm;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perm = Manifest.permission.READ_MEDIA_IMAGES;
        } else {
            perm = Manifest.permission.READ_EXTERNAL_STORAGE;
        }

        if (ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED) {
            loadTodayPhotos();
        } else {
            permLauncher.launch(perm);
        }
    }

    private void loadTodayPhotos() {
        showLoading("正在读取今日照片…");

        executor.execute(() -> {
            List<Uri> result = new ArrayList<>();

            // 今天的起止时间戳（毫秒）
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long todayStart = cal.getTimeInMillis();

            cal.add(Calendar.DAY_OF_MONTH, 1);
            long todayEnd = cal.getTimeInMillis();

            // Android 10+ 统一用 MediaStore.Images
            ContentResolver cr = getContentResolver();
            Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;

            String[] projection = { MediaStore.Images.Media._ID };
            String selection = MediaStore.Images.Media.DATE_TAKEN + " >= ? AND "
                    + MediaStore.Images.Media.DATE_TAKEN + " < ?";
            String[] selectionArgs = {
                    String.valueOf(todayStart),
                    String.valueOf(todayEnd)
            };
            String sortOrder = MediaStore.Images.Media.DATE_TAKEN + " DESC";

            Cursor cursor = null;
            try {
                cursor = cr.query(collection, projection, selection, selectionArgs, sortOrder);
                if (cursor != null) {
                    while (cursor.moveToNext()) {
                        long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                        Uri uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                String.valueOf(id));
                        result.add(uri);
                    }
                }
            } catch (Exception e) {
                mainHandler.post(() ->
                        Toast.makeText(this, "读取相册失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            } finally {
                if (cursor != null) cursor.close();
            }

            final int count = result.size();

            mainHandler.post(() -> {
                photoUris.clear();
                photoUris.addAll(result);
                adapter.notifyDataSetChanged();

                if (count == 0) {
                    showEmpty();
                } else {
                    showPhotos(count);
                }
            });
        });
    }

    private void showLoading(String msg) {
        layoutLoading.setVisibility(View.VISIBLE);
        rvPhotos.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        tvLoading.setText(msg);
    }

    private void showPhotos(int count) {
        layoutLoading.setVisibility(View.GONE);
        rvPhotos.setVisibility(View.VISIBLE);
        layoutEmpty.setVisibility(View.GONE);
        tvCount.setText(count + " 张");
    }

    private void showEmpty() {
        layoutLoading.setVisibility(View.GONE);
        rvPhotos.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.VISIBLE);
        tvCount.setText("0 张");
    }

    // ---- RecyclerView Adapter ----

    private class PhotoAdapter extends RecyclerView.Adapter<PhotoAdapter.ViewHolder> {

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_photo, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Uri uri = photoUris.get(position);
            Glide.with(holder.ivPhoto.getContext())
                    .load(uri)
                    .centerCrop()
                    .placeholder(android.R.color.darker_gray)
                    .into(holder.ivPhoto);

            holder.itemView.setOnClickListener(v -> {
                // 点击用系统相册查看器打开
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, "image/*");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(TodayPhotosActivity.this, "无法打开图片", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @Override
        public int getItemCount() {
            return photoUris.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivPhoto;
            ViewHolder(View itemView) {
                super(itemView);
                ivPhoto = itemView.findViewById(R.id.iv_photo);
            }
        }
    }
}
