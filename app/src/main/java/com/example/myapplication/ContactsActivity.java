package com.example.myapplication;

import android.Manifest;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.AsyncTask;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * 通讯录 Activity
 * - 运行时申请 READ_CONTACTS 权限
 * - AsyncTask 异步读取联系人（姓名 + 电话）
 * - RecyclerView 展示，支持实时搜索
 * - 头像显示姓名首字，点击电话图标拨号
 */
public class ContactsActivity extends AppCompatActivity {

    private LinearLayout layoutPermissionDenied;
    private LinearLayout layoutLoading;
    private LinearLayout layoutEmpty;
    private RecyclerView rvContacts;
    private TextView tvContactsCount;
    private EditText etSearch;
    private Button btnRequestPerm;

    private ContactsAdapter adapter;

    private final ActivityResultLauncher<String> requestPermLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) {
                            loadContacts();
                        } else {
                            showPermissionDenied();
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contacts);

        layoutPermissionDenied = findViewById(R.id.layout_permission_denied);
        layoutLoading          = findViewById(R.id.layout_loading);
        layoutEmpty            = findViewById(R.id.layout_empty);
        rvContacts             = findViewById(R.id.rv_contacts);
        tvContactsCount        = findViewById(R.id.tv_contacts_count);
        etSearch               = findViewById(R.id.et_search);
        btnRequestPerm         = findViewById(R.id.btn_request_perm);

        // 搜索框 hint 颜色（XML 不支持 hintTextColor，改用代码设置）
        etSearch.setHintTextColor(0x44FFFFFF);

        // RecyclerView 设置
        rvContacts.setLayoutManager(new LinearLayoutManager(this));

        // 重新申请权限按钮
        btnRequestPerm.setOnClickListener(v -> checkAndRequestPermission());

        // 搜索监听
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                if (adapter != null) {
                    adapter.filter(s.toString());
                    updateCountLabel();
                    // 空状态切换
                    if (adapter.getFilteredCount() == 0) {
                        rvContacts.setVisibility(View.GONE);
                        layoutEmpty.setVisibility(View.VISIBLE);
                    } else {
                        rvContacts.setVisibility(View.VISIBLE);
                        layoutEmpty.setVisibility(View.GONE);
                    }
                }
            }
        });

        // 入场动画
        View header = findViewById(R.id.contacts_header);
        animateEnter(header, 0);

        // 检查权限
        checkAndRequestPermission();
    }

    // -----------------------------------------------------------------------
    // 权限相关
    // -----------------------------------------------------------------------

    private void checkAndRequestPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED) {
            loadContacts();
        } else {
            requestPermLauncher.launch(Manifest.permission.READ_CONTACTS);
        }
    }

    private void showPermissionDenied() {
        layoutLoading.setVisibility(View.GONE);
        rvContacts.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutPermissionDenied.setVisibility(View.VISIBLE);
    }

    // -----------------------------------------------------------------------
    // 读取通讯录（AsyncTask 异步，避免主线程卡顿）
    // -----------------------------------------------------------------------

    @SuppressWarnings("deprecation")
    private void loadContacts() {
        layoutPermissionDenied.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        rvContacts.setVisibility(View.GONE);
        layoutLoading.setVisibility(View.VISIBLE);

        new LoadContactsTask().execute();
    }

    @SuppressWarnings("deprecation")
    private class LoadContactsTask extends AsyncTask<Void, Void, List<ContactItem>> {

        @Override
        protected List<ContactItem> doInBackground(Void... voids) {
            List<ContactItem> result = new ArrayList<>();
            if (ContextCompat.checkSelfPermission(ContactsActivity.this,
                    Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                return result;
            }

            // 先读取所有联系人 ID + 姓名
            Cursor nameCursor = getContentResolver().query(
                    ContactsContract.Contacts.CONTENT_URI,
                    new String[]{
                            ContactsContract.Contacts._ID,
                            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                            ContactsContract.Contacts.HAS_PHONE_NUMBER
                    },
                    null, null,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY + " ASC"
            );

            if (nameCursor == null) return result;

            while (nameCursor.moveToNext()) {
                int idIdx = nameCursor.getColumnIndex(ContactsContract.Contacts._ID);
                int nameIdx = nameCursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY);
                int hasPhoneIdx = nameCursor.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER);

                if (idIdx < 0 || nameIdx < 0) continue;

                String contactId = nameCursor.getString(idIdx);
                String name      = nameCursor.getString(nameIdx);
                int hasPhone     = hasPhoneIdx >= 0 ? nameCursor.getInt(hasPhoneIdx) : 0;

                String phone = "";
                if (hasPhone > 0) {
                    // 读取该联系人的第一个电话号码
                    Cursor phoneCursor = getContentResolver().query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
                            ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
                            new String[]{contactId},
                            null
                    );
                    if (phoneCursor != null) {
                        if (phoneCursor.moveToFirst()) {
                            int phoneIdx = phoneCursor.getColumnIndex(
                                    ContactsContract.CommonDataKinds.Phone.NUMBER);
                            if (phoneIdx >= 0) {
                                phone = phoneCursor.getString(phoneIdx);
                            }
                        }
                        phoneCursor.close();
                    }
                }

                result.add(new ContactItem(name, phone));
            }
            nameCursor.close();
            return result;
        }

        @Override
        protected void onPostExecute(List<ContactItem> contacts) {
            layoutLoading.setVisibility(View.GONE);

            if (contacts.isEmpty()) {
                layoutEmpty.setVisibility(View.VISIBLE);
                tvContactsCount.setText("共 0 位联系人");
                return;
            }

            adapter = new ContactsAdapter(ContactsActivity.this, contacts);
            rvContacts.setAdapter(adapter);
            rvContacts.setVisibility(View.VISIBLE);
            updateCountLabel();

            // 列表入场动画
            rvContacts.setAlpha(0f);
            rvContacts.animate().alpha(1f).setDuration(350)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    private void updateCountLabel() {
        int total    = adapter != null ? adapter.getItemCount() : 0;
        int filtered = adapter != null ? adapter.getFilteredCount() : 0;
        String query = etSearch.getText().toString().trim();
        if (query.isEmpty()) {
            tvContactsCount.setText("共 " + total + " 位联系人");
        } else {
            tvContactsCount.setText("搜索结果：" + filtered + " / " + total);
        }
    }

    // -----------------------------------------------------------------------
    // 工具
    // -----------------------------------------------------------------------

    private void animateEnter(View view, long delay) {
        view.setAlpha(0f);
        view.setTranslationY(50f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(500)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .start();
    }
}
