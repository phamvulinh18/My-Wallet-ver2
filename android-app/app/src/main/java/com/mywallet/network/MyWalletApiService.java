package com.mywallet.network;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

public interface MyWalletApiService {

    @POST("auth/register")
    Call<ApiModels.ApiResponse<ApiModels.AuthPayload>> register(@Body ApiModels.RegisterRequest request);

    @POST("auth/login")
    Call<ApiModels.ApiResponse<ApiModels.AuthPayload>> login(@Body ApiModels.LoginRequest request);

    @GET("users/me")
    Call<ApiModels.ApiResponse<ApiModels.UserDto>> getMe();

    @PUT("users/me/onboarding")
    Call<ApiModels.ApiResponse<ApiModels.UserDto>> updateOnboarding(@Body ApiModels.OnboardingRequest request);

    @GET("transactions")
    Call<ApiModels.ApiResponse<List<ApiModels.TxSyncDto>>> getTransactions();

    @POST("transactions")
    Call<ApiModels.ApiResponse<ApiModels.TxSyncDto>> upsertTransaction(@Body ApiModels.TxSyncDto tx);

    @POST("transactions/batch-sync")
    Call<ApiModels.ApiResponse<List<ApiModels.TxSyncDto>>> batchSyncTransactions(@Body ApiModels.BatchSyncRequest request);

    @DELETE("transactions/{clientUuid}")
    Call<ApiModels.ApiResponse<Object>> deleteTransaction(@Path("clientUuid") String clientUuid);
}
