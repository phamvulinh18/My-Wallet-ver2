package com.mywallet.activities;

import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.view.animation.PathInterpolator;

import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;
import com.mywallet.databinding.ActivityAuthBinding;
import com.mywallet.network.ApiClient;
import com.mywallet.network.ApiModels;
import com.mywallet.network.AuthSessionManager;
import com.mywallet.repositories.TransactionRepository;
import com.mywallet.repositories.WalletDatabaseHelper;
import com.mywallet.utils.AppToast;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Màn hình Đăng nhập / Đăng ký ngoài cùng tích hợp trực tiếp Spring Boot Backend + MySQL + SQLite cache.
 */
public class AuthActivity extends AppCompatActivity {

    private ActivityAuthBinding binding;
    private AuthSessionManager sessionManager;
    private final PathInterpolator liquidEase = new PathInterpolator(0.22f, 1f, 0.36f, 1f);

    private boolean isRegisterMode = false;
    private boolean passwordVisible = false;
    private boolean isBusy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = AuthSessionManager.getInstance(this);

        // Nếu đã có phiên JWT hợp lệ -> điều hướng thẳng vào đúng màn hình
        if (sessionManager.isLoggedIn() && !getIntent().getBooleanExtra("force_auth", false)) {
            if (sessionManager.isOnboardingCompleted()) {
                startActivity(new Intent(this, HomeActivity.class));
            } else {
                startActivity(new Intent(this, MainActivity.class));
            }
            finish();
            return;
        }

        binding = ActivityAuthBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        configureSystemBarsLight();

        setupListeners();
        binding.getRoot().post(() -> positionSegmentPill(false));
    }

    private void configureSystemBarsLight() {
        getWindow().setStatusBarColor(Color.parseColor("#F0F6FD"));
        getWindow().setNavigationBarColor(Color.parseColor("#F0F6FD"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
    }

    private void setupListeners() {
        binding.tabSignIn.setOnClickListener(v -> switchMode(false));
        binding.tabSignUp.setOnClickListener(v -> switchMode(true));

        binding.btnTogglePassword.setOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            int type = passwordVisible
                    ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            binding.etPassword.setInputType(type);
            binding.etConfirmPassword.setInputType(type);
            binding.etPassword.setSelection(binding.etPassword.getText().length());
            binding.btnTogglePassword.setColorFilter(passwordVisible
                    ? Color.parseColor("#3B82F6") : Color.parseColor("#64748B"));
        });

        binding.btnAuthSubmit.setOnClickListener(v -> {
            if (isBusy) return;
            if (isRegisterMode) {
                submitRegister();
            } else {
                submitLogin();
            }
        });
    }

    private void switchMode(boolean register) {
        if (isRegisterMode == register) return;
        isRegisterMode = register;
        positionSegmentPill(true);

        binding.tabSignIn.setTextColor(getColor(register ? R.color.text_secondary : R.color.white));
        binding.tabSignUp.setTextColor(getColor(register ? R.color.white : R.color.text_secondary));

        binding.groupUsername.setVisibility(register ? View.VISIBLE : View.GONE);
        binding.groupConfirmPassword.setVisibility(register ? View.VISIBLE : View.GONE);
        binding.tvIdentifierLabel.setText(register ? "EMAIL ĐĂNG KÝ" : "EMAIL HOẶC TÊN ĐĂNG NHẬP");
        binding.etIdentifier.setHint(register ? "Email" : "Email or username");
        binding.tvAuthSubmit.setText(register ? "Tạo tài khoản & Thiết lập ví" : "Đăng nhập");
    }

    private void positionSegmentPill(boolean animate) {
        int containerW = binding.flAuthSegmentContainer.getWidth();
        if (containerW <= 0) return;
        int pad = binding.flAuthSegmentContainer.getPaddingLeft();
        int tabW = (containerW - pad * 2) / 2;
        ViewGroup.LayoutParams lp = binding.viewAuthSegmentPill.getLayoutParams();
        lp.width = tabW;
        binding.viewAuthSegmentPill.setLayoutParams(lp);

        float targetX = isRegisterMode ? tabW : 0f;
        if (animate) {
            binding.viewAuthSegmentPill.animate()
                    .translationX(targetX)
                    .setDuration(280)
                    .setInterpolator(liquidEase)
                    .start();
        } else {
            binding.viewAuthSegmentPill.setTranslationX(targetX);
        }
    }

    private void setBusy(boolean busy) {
        isBusy = busy;
        binding.pbAuthLoading.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.tvAuthSubmit.setVisibility(busy ? View.INVISIBLE : View.VISIBLE);
        binding.btnAuthSubmit.setAlpha(busy ? 0.78f : 1f);
    }

    private void submitLogin() {
        String identifier = binding.etIdentifier.getText().toString().trim();
        String password = binding.etPassword.getText().toString();

        if (identifier.isEmpty()) {
            AppToast.info(this, "Vui lòng nhập email hoặc tên đăng nhập!");
            return;
        }
        if (password.length() < 6) {
            AppToast.info(this, "Mật khẩu cần tối thiểu 6 ký tự!");
            return;
        }

        setBusy(true);
        ApiClient.getService(this)
                .login(new ApiModels.LoginRequest(identifier, password))
                .enqueue(new Callback<ApiModels.ApiResponse<ApiModels.AuthPayload>>() {
                    @Override
                    public void onResponse(Call<ApiModels.ApiResponse<ApiModels.AuthPayload>> call,
                                           Response<ApiModels.ApiResponse<ApiModels.AuthPayload>> response) {
                        setBusy(false);
                        if (response.isSuccessful() && response.body() != null && response.body().data != null) {
                            handleAuthSuccess(response.body().data, false);
                        } else {
                            String msg = ApiClient.extractErrorMessage(response, "Đăng nhập thất bại!");
                            AppToast.error(AuthActivity.this, msg);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiModels.ApiResponse<ApiModels.AuthPayload>> call, Throwable t) {
                        setBusy(false);
                        AppToast.error(AuthActivity.this, "Không kết nối được server MySQL (" + t.getMessage() + ")");
                    }
                });
    }

    private void submitRegister() {
        String username = binding.etUsername.getText().toString().trim();
        String email = binding_etEmailSafe();
        String password = binding.etPassword.getText().toString();
        String confirm = binding.etConfirmPassword.getText().toString();

        if (username.length() < 3) {
            AppToast.info(this, "Tên đăng nhập phải có ít nhất 3 ký tự!");
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            AppToast.info(this, "Vui lòng nhập đúng định dạng email!");
            return;
        }
        if (password.length() < 6) {
            AppToast.info(this, "Mật khẩu cần tối thiểu 6 ký tự!");
            return;
        }
        if (!password.equals(confirm)) {
            AppToast.error(this, "Mật khẩu xác nhận chưa khớp!");
            return;
        }

        setBusy(true);
        ApiClient.getService(this)
                .register(new ApiModels.RegisterRequest(username, email, password, username))
                .enqueue(new Callback<ApiModels.ApiResponse<ApiModels.AuthPayload>>() {
                    @Override
                    public void onResponse(Call<ApiModels.ApiResponse<ApiModels.AuthPayload>> call,
                                           Response<ApiModels.ApiResponse<ApiModels.AuthPayload>> response) {
                        setBusy(false);
                        if (response.isSuccessful() && response.body() != null && response.body().data != null) {
                            handleAuthSuccess(response.body().data, true);
                        } else {
                            String msg = ApiClient.extractErrorMessage(response, "Đăng ký thất bại!");
                            AppToast.error(AuthActivity.this, msg);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiModels.ApiResponse<ApiModels.AuthPayload>> call, Throwable t) {
                        setBusy(false);
                        AppToast.error(AuthActivity.this, "Không kết nối được server MySQL (" + t.getMessage() + ")");
                    }
                });
    }

    private void handleAuthSuccess(ApiModels.AuthPayload payload, boolean isNewRegister) {
        sessionManager.saveAuthPayload(payload);
        persistUserLocal(payload.user);
        TransactionRepository.getInstance(this).reloadForCurrentUser();
        TransactionRepository.getInstance(this).syncWithServerAsync(null);

        if (isNewRegister || payload.user == null || !payload.user.onboardingCompleted) {
            AppToast.success(this, isNewRegister ? "Tạo tài khoản thành công!" : "Chào mừng quay lại!");
            Intent i = new Intent(this, MainActivity.class);
            startActivity(i);
            overridePendingTransition(R.anim.tab_slide_in_right, R.anim.tab_slide_out_left);
            finish();
        } else {
            AppToast.success(this, "Đăng nhập thành công!");
            openHome();
        }
    }

    private void openHome() {
        Intent i = new Intent(this, HomeActivity.class);
        startActivity(i);
        overridePendingTransition(R.anim.tab_slide_in_right, R.anim.tab_slide_out_left);
        finish();
    }

    private void persistUserLocal(ApiModels.UserDto u) {
        if (u == null) return;
        WalletDatabaseHelper.getInstance(this).upsertLocalUser(
                u.id,
                u.username,
                u.email,
                u.fullName,
                u.avatarUrl,
                u.defaultCurrency,
                u.appLanguage,
                u.voiceLanguage,
                u.onboardingCompleted
        );
    }

    private String binding_etEmailSafe() {
        return binding.etIdentifier.getText().toString().trim();
    }
}
