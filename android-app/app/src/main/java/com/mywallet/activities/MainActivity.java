package com.mywallet.activities;

import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mywallet.R;
import com.mywallet.adapters.CurrencyAdapter;
import com.mywallet.adapters.VoiceLanguageAdapter;
import com.mywallet.databinding.ActivityMainBinding;
import com.mywallet.utils.AppToast;
import com.mywallet.models.CurrencyModel;
import com.mywallet.models.VoiceLanguageModel;
import com.mywallet.network.ApiClient;
import com.mywallet.network.ApiModels;
import com.mywallet.network.AuthSessionManager;
import com.mywallet.repositories.CurrencyRepository;
import com.mywallet.repositories.WalletDatabaseHelper;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Activity chính thiết lập ban đầu (Onboarding).
 * - Chọn ảnh đại diện có validation kích thước < 6MB.
 * - Bottom Sheet chọn tiền tệ (chuẩn ảnh mẫu).
 * - Bottom Sheet chọn ngôn ngữ nói (chuẩn ảnh mẫu với nút Đóng góc trái và ví dụ giọng nói).
 */
public class MainActivity extends AppCompatActivity {

    private static final long MAX_IMAGE_SIZE_BYTES = 6 * 1024 * 1024; // 6MB

    private ActivityMainBinding binding;
    private final List<CurrencyModel> currencyList = new ArrayList<>();
    private final List<VoiceLanguageModel> voiceLanguageList = new ArrayList<>();

    private CurrencyModel currentCurrency;
    private VoiceLanguageModel currentVoiceLanguage;
    private String selectedAppLanguage = "vi";
    private String selectedAvatarUri;
    private ActivityResultLauncher<String> imagePickerLauncher;
    private ActivityResultLauncher<Intent> cameraLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        initData();
        setupImagePicker();
        setupListeners();
    }

    private void initData() {
        // Khởi tạo danh mục tiền tệ
        currencyList.clear();
        currencyList.addAll(CurrencyRepository.getAllCurrencies());
        currentCurrency = currencyList.get(0);
        updateCurrencyUI(currentCurrency);

        // Khởi tạo danh mục ngôn ngữ nói (theo ảnh mẫu)
        voiceLanguageList.clear();
        voiceLanguageList.add(new VoiceLanguageModel("en", "English", "lunch twenty dollars", R.drawable.flag_us));
        voiceLanguageList.add(new VoiceLanguageModel("vi", "Tiếng Việt", "ăn trưa 50k", R.drawable.flag_vn));
        voiceLanguageList.add(new VoiceLanguageModel("ja", "日本語", "ランチ 1500円", R.drawable.flag_jp));
        voiceLanguageList.add(new VoiceLanguageModel("kr", "한국어", "점심 만 오천원", R.drawable.flag_kr));
        voiceLanguageList.add(new VoiceLanguageModel("zh-cn", "简体中文", "午餐 250块", R.drawable.flag_cn));
        voiceLanguageList.add(new VoiceLanguageModel("zh-tw", "繁體中文", "午餐 250塊", R.drawable.flag_tw));
        voiceLanguageList.add(new VoiceLanguageModel("fr", "Français", "déjeuner vingt euros", R.drawable.flag_eu));

        currentVoiceLanguage = voiceLanguageList.get(1); // Mặc định Tiếng Việt
        updateVoiceLanguageUI(currentVoiceLanguage);

        String savedName = AuthSessionManager.getInstance(this).getFullName();
        if (savedName != null && !savedName.isEmpty()) {
            binding.etName.setText(savedName);
        }
    }

    private void setupImagePicker() {
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        handleSelectedAvatar(uri);
                    }
                }
        );

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        String uriStr = result.getData().getStringExtra(CameraActivity.EXTRA_IMAGE_URI);
                        if (uriStr != null) {
                            handleSelectedAvatar(Uri.parse(uriStr));
                        }
                    }
                }
        );
    }

    private void handleSelectedAvatar(Uri uri) {
        long fileSize = getFileSize(uri);
        if (fileSize > MAX_IMAGE_SIZE_BYTES) {
            double sizeInMb = (double) fileSize / (1024 * 1024);
            AppToast.error(
                    this,
                    String.format("Ảnh quá lớn (%.2f MB). Kích thước tối đa cho phép là 6MB!", sizeInMb)
            );
        } else {
            selectedAvatarUri = uri.toString();
            binding.ivUserAvatar.setImageURI(uri);
            binding.ivUserAvatar.setVisibility(View.VISIBLE);
            binding.ivCamera.setVisibility(View.GONE);
            AppToast.success(this, "Đã cập nhật ảnh đại diện thành công!");
        }
    }

    private long getFileSize(Uri uri) {
        try (AssetFileDescriptor afd = getContentResolver().openAssetFileDescriptor(uri, "r")) {
            if (afd != null) {
                return afd.getLength();
            }
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return 0;
    }

    private void updateCurrencyUI(CurrencyModel item) {
        currentCurrency = item;
        binding.ivCurrencyFlag.setImageResource(item.getFlagResId());
        binding.tvCurrencyName.setText(item.getName());
        binding.tvCurrencyCode.setText(item.getCode());
    }

    private void updateVoiceLanguageUI(VoiceLanguageModel item) {
        currentVoiceLanguage = item;
        binding.ivVoiceFlag.setImageResource(item.getFlagResId());
        binding.tvVoiceLangName.setText(item.getName());
    }

    private void setupListeners() {
        // Click Avatar hoặc nút Thêm ảnh để mở CameraActivity
        View.OnClickListener openCameraListener = v -> {
            Intent intent = new Intent(this, CameraActivity.class);
            intent.putExtra(CameraActivity.EXTRA_MODE, CameraActivity.MODE_AVATAR);
            cameraLauncher.launch(intent);
        };
        binding.layoutAvatar.setOnClickListener(openCameraListener);
        binding.tvAddPhoto.setOnClickListener(openCameraListener);

        // Currency picker bottom sheet
        binding.rowCurrency.setOnClickListener(v -> showCurrencyBottomSheet());

        // Voice language picker bottom sheet (theo ảnh mẫu)
        binding.rowVoiceLanguage.setOnClickListener(v -> showVoiceLanguageBottomSheet());

        // Language horizontal tabs
        binding.btnLangVi.setOnClickListener(v -> selectLanguage("vi"));
        binding.btnLangEn.setOnClickListener(v -> selectLanguage("en"));
        binding.btnLangJa.setOnClickListener(v -> selectLanguage("ja"));
        binding.btnLangKr.setOnClickListener(v -> selectLanguage("kr"));
        binding.btnLangEu.setOnClickListener(v -> selectLanguage("eu"));

        // Start Button -> Save Onboarding to SQLite + MySQL DB -> Open IntroActivity
        binding.btnStart.setOnClickListener(v -> {
            String name = binding.etName.getText().toString().trim();
            if (name.isEmpty()) {
                AppToast.info(this, "Vui lòng nhập tên của bạn để tiếp tục!");
                return;
            }
            String currencyCode = currentCurrency != null ? currentCurrency.getCode() : "VND";
            String voiceId = currentVoiceLanguage != null ? currentVoiceLanguage.getId() : "vi";

            AuthSessionManager sm = AuthSessionManager.getInstance(this);
            sm.markOnboardingLocal(name, currencyCode, selectedAppLanguage, voiceId, selectedAvatarUri);
            if (sm.getUserId() > 0) {
                WalletDatabaseHelper.getInstance(this).upsertLocalUser(
                        sm.getUserId(), sm.getUsername(), sm.getEmail(), name,
                        selectedAvatarUri, currencyCode, selectedAppLanguage, voiceId, true
                );
            }

            if (sm.isLoggedIn()) {
                binding.btnStart.setEnabled(false);
                ApiModels.OnboardingRequest req = new ApiModels.OnboardingRequest();
                req.fullName = name;
                req.avatarUrl = selectedAvatarUri;
                req.defaultCurrency = currencyCode;
                req.appLanguage = selectedAppLanguage;
                req.voiceLanguage = voiceId;
                req.onboardingCompleted = true;

                ApiClient.getService(this).updateOnboarding(req).enqueue(new Callback<ApiModels.ApiResponse<ApiModels.UserDto>>() {
                    @Override
                    public void onResponse(Call<ApiModels.ApiResponse<ApiModels.UserDto>> call,
                                           Response<ApiModels.ApiResponse<ApiModels.UserDto>> response) {
                        binding.btnStart.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null && response.body().data != null) {
                            sm.saveUser(response.body().data);
                        }
                        AppToast.success(MainActivity.this, "Đã lưu hồ sơ vào Database!");
                        startActivity(new Intent(MainActivity.this, IntroActivity.class));
                        finish();
                    }

                    @Override
                    public void onFailure(Call<ApiModels.ApiResponse<ApiModels.UserDto>> call, Throwable t) {
                        binding.btnStart.setEnabled(true);
                        AppToast.info(MainActivity.this, "Đã lưu hồ sơ cục bộ, sẽ đồng bộ khi có mạng");
                        startActivity(new Intent(MainActivity.this, IntroActivity.class));
                        finish();
                    }
                });
            } else {
                startActivity(new Intent(this, IntroActivity.class));
                finish();
            }
        });
    }

    private void showCurrencyBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this, com.google.android.material.R.style.Theme_Design_BottomSheetDialog);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_currency_picker, null);
        dialog.setContentView(dialogView);

        RecyclerView rv = dialogView.findViewById(R.id.rvCurrencies);
        EditText etSearch = dialogView.findViewById(R.id.etSearchCurrency);
        TextView btnDone = dialogView.findViewById(R.id.btnDone);

        rv.setLayoutManager(new LinearLayoutManager(this));
        CurrencyAdapter adapter = new CurrencyAdapter(currencyList, currentCurrency.getCode(), item -> {
            updateCurrencyUI(item);
        });
        rv.setAdapter(adapter);

        btnDone.setOnClickListener(v -> dialog.dismiss());

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        dialog.show();
    }

    private void showVoiceLanguageBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this, com.google.android.material.R.style.Theme_Design_BottomSheetDialog);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_voice_language_picker, null);
        dialog.setContentView(dialogView);

        RecyclerView rv = dialogView.findViewById(R.id.rvVoiceLanguages);
        TextView btnClose = dialogView.findViewById(R.id.btnCloseVoice);

        rv.setLayoutManager(new LinearLayoutManager(this));
        VoiceLanguageAdapter adapter = new VoiceLanguageAdapter(voiceLanguageList, currentVoiceLanguage.getId(), item -> {
            updateVoiceLanguageUI(item);
            dialog.dismiss();
            Toast.makeText(this, "Đã chọn ngôn ngữ nói: " + item.getName(), Toast.LENGTH_SHORT).show();
        });
        rv.setAdapter(adapter);

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void selectLanguage(String lang) {
        selectedAppLanguage = lang;
        resetLangStyles();
        switch (lang) {
            case "vi":
                binding.btnLangVi.setBackgroundResource(R.drawable.bg_lang_selected);
                binding.tvLangViTitle.setTextColor(getColor(R.color.primary_dark));
                break;
            case "en":
                binding.btnLangEn.setBackgroundResource(R.drawable.bg_lang_selected);
                binding.tvLangEnTitle.setTextColor(getColor(R.color.primary_dark));
                break;
            case "ja":
                binding.btnLangJa.setBackgroundResource(R.drawable.bg_lang_selected);
                binding.tvLangJaTitle.setTextColor(getColor(R.color.primary_dark));
                break;
            case "kr":
                binding.btnLangKr.setBackgroundResource(R.drawable.bg_lang_selected);
                binding.tvLangKrTitle.setTextColor(getColor(R.color.primary_dark));
                break;
            case "eu":
                binding.btnLangEu.setBackgroundResource(R.drawable.bg_lang_selected);
                binding.tvLangEuTitle.setTextColor(getColor(R.color.primary_dark));
                break;
        }
    }

    private void resetLangStyles() {
        binding.btnLangVi.setBackgroundResource(R.drawable.bg_lang_unselected);
        binding.tvLangViTitle.setTextColor(getColor(R.color.text_secondary));

        binding.btnLangEn.setBackgroundResource(R.drawable.bg_lang_unselected);
        binding.tvLangEnTitle.setTextColor(getColor(R.color.text_secondary));

        binding.btnLangJa.setBackgroundResource(R.drawable.bg_lang_unselected);
        binding.tvLangJaTitle.setTextColor(getColor(R.color.text_secondary));

        binding.btnLangKr.setBackgroundResource(R.drawable.bg_lang_unselected);
        binding.tvLangKrTitle.setTextColor(getColor(R.color.text_secondary));

        binding.btnLangEu.setBackgroundResource(R.drawable.bg_lang_unselected);
        binding.tvLangEuTitle.setTextColor(getColor(R.color.text_secondary));
    }
}
