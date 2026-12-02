package com.mywallet.network;

import android.content.Context;
import android.os.Build;

import com.google.gson.Gson;
import com.mywallet.BuildConfig;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {

    private static Retrofit retrofit;
    private static String activeBaseUrl;
    private static final Gson GSON = new Gson();

    private static String resolveDefaultBaseUrl(Context context) {
        String custom = AuthSessionManager.getInstance(context).getCustomBaseUrl();
        if (custom != null && !custom.trim().isEmpty()) {
            return custom.endsWith("/") ? custom : custom + "/";
        }
        boolean isEmulator = Build.FINGERPRINT.contains("generic")
                || Build.FINGERPRINT.contains("emulator")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for x86");
        if (isEmulator) {
            return "http://10.0.2.2:8888/api/v1/";
        }
        return BuildConfig.API_BASE_URL;
    }

    public static synchronized MyWalletApiService getService(Context context) {
        String targetUrl = resolveDefaultBaseUrl(context);
        if (retrofit == null || !targetUrl.equals(activeBaseUrl)) {
            activeBaseUrl = targetUrl;
            final Context appCtx = context.getApplicationContext();

            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .writeTimeout(10, TimeUnit.SECONDS)
                    .addInterceptor(chain -> {
                        Request original = chain.request();
                        String token = AuthSessionManager.getInstance(appCtx).getAccessToken();
                        Request.Builder rb = original.newBuilder()
                                .header("Accept", "application/json");
                        if (token != null && !token.isEmpty()) {
                            rb.header("Authorization", "Bearer " + token);
                        }
                        return chain.proceed(rb.build());
                    })
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(activeBaseUrl)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit.create(MyWalletApiService.class);
    }

    public static synchronized void resetClient() {
        retrofit = null;
        activeBaseUrl = null;
    }

    public static String extractErrorMessage(Response<?> response, String fallback) {
        if (response == null) return fallback;
        try (ResponseBody err = response.errorBody()) {
            if (err != null) {
                String raw = err.string();
                ApiModels.ApiResponse<?> parsed = GSON.fromJson(raw, ApiModels.ApiResponse.class);
                if (parsed != null && parsed.message != null && !parsed.message.isEmpty()) {
                    return parsed.message;
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}
