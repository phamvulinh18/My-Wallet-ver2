package com.mywallet.network;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Quản lý phiên đăng nhập JWT & hồ sơ người dùng đồng bộ với Backend + SQLite.
 */
public class AuthSessionManager {

    private static final String PREFS = "my_wallet_auth_session";
    private static final String KEY_TOKEN = "access_token";
    private static final String KEY_REFRESH = "refresh_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_AVATAR = "avatar_url";
    private static final String KEY_CURRENCY = "default_currency";
    private static final String KEY_APP_LANG = "app_language";
    private static final String KEY_VOICE_LANG = "voice_language";
    private static final String KEY_ONBOARDED = "onboarding_completed";
    private static final String KEY_BASE_URL = "custom_base_url";

    private static AuthSessionManager instance;
    private final SharedPreferences prefs;
    private final SharedPreferences legacyPrefs;

    private AuthSessionManager(Context context) {
        Context app = context.getApplicationContext();
        this.prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.legacyPrefs = app.getSharedPreferences("my_wallet_prefs", Context.MODE_PRIVATE);
    }

    public static synchronized AuthSessionManager getInstance(Context context) {
        if (instance == null) {
            instance = new AuthSessionManager(context);
        }
        return instance;
    }

    public void saveAuthPayload(ApiModels.AuthPayload payload) {
        if (payload == null || payload.user == null) return;
        SharedPreferences.Editor e = prefs.edit()
                .putString(KEY_TOKEN, payload.accessToken)
                .putString(KEY_REFRESH, payload.refreshToken);
        applyUserFields(e, payload.user);
        e.apply();
        syncLegacyName(payload.user.fullName, payload.user.username);
    }

    public void saveUser(ApiModels.UserDto user) {
        if (user == null) return;
        SharedPreferences.Editor e = prefs.edit();
        applyUserFields(e, user);
        e.apply();
        syncLegacyName(user.fullName, user.username);
    }

    private void applyUserFields(SharedPreferences.Editor e, ApiModels.UserDto u) {
        e.putLong(KEY_USER_ID, u.id);
        e.putString(KEY_USERNAME, u.username != null ? u.username : "");
        e.putString(KEY_EMAIL, u.email != null ? u.email : "");
        e.putString(KEY_FULL_NAME, u.fullName != null ? u.fullName : u.username);
        if (u.avatarUrl != null) e.putString(KEY_AVATAR, u.avatarUrl);
        e.putString(KEY_CURRENCY, u.defaultCurrency != null ? u.defaultCurrency : "VND");
        e.putString(KEY_APP_LANG, u.appLanguage != null ? u.appLanguage : "vi");
        e.putString(KEY_VOICE_LANG, u.voiceLanguage != null ? u.voiceLanguage : "vi");
        e.putBoolean(KEY_ONBOARDED, u.onboardingCompleted);
    }

    private void syncLegacyName(String fullName, String username) {
        String display = (fullName != null && !fullName.trim().isEmpty()) ? fullName.trim() : username;
        if (display != null && !display.isEmpty()) {
            legacyPrefs.edit().putString("user_name", display).apply();
        }
    }

    public void markOnboardingLocal(String fullName, String currency, String appLang, String voiceLang, String avatarUri) {
        prefs.edit()
                .putString(KEY_FULL_NAME, fullName)
                .putString(KEY_CURRENCY, currency)
                .putString(KEY_APP_LANG, appLang)
                .putString(KEY_VOICE_LANG, voiceLang)
                .putString(KEY_AVATAR, avatarUri)
                .putBoolean(KEY_ONBOARDED, true)
                .apply();
        syncLegacyName(fullName, getUsername());
    }

    public void clearSession() {
        String savedUrl = prefs.getString(KEY_BASE_URL, null);
        prefs.edit().clear().apply();
        if (savedUrl != null) {
            prefs.edit().putString(KEY_BASE_URL, savedUrl).apply();
        }
        legacyPrefs.edit().clear().apply();
    }

    public boolean isLoggedIn() {
        String tok = getAccessToken();
        return tok != null && !tok.isEmpty() && getUserId() > 0;
    }

    public boolean isOnboardingCompleted() {
        return prefs.getBoolean(KEY_ONBOARDED, false);
    }

    public String getAccessToken() {
        return prefs.getString(KEY_TOKEN, null);
    }

    public long getUserId() {
        return prefs.getLong(KEY_USER_ID, 0L);
    }

    public String getUsername() {
        return prefs.getString(KEY_USERNAME, "");
    }

    public String getEmail() {
        return prefs.getString(KEY_EMAIL, "");
    }

    public String getFullName() {
        String fn = prefs.getString(KEY_FULL_NAME, "");
        return !fn.isEmpty() ? fn : getUsername();
    }

    public String getDefaultCurrency() {
        return prefs.getString(KEY_CURRENCY, "VND");
    }

    public String getAvatarUrl() {
        return prefs.getString(KEY_AVATAR, null);
    }

    public void setCustomBaseUrl(String url) {
        prefs.edit().putString(KEY_BASE_URL, url).apply();
    }

    public String getCustomBaseUrl() {
        return prefs.getString(KEY_BASE_URL, null);
    }
}
