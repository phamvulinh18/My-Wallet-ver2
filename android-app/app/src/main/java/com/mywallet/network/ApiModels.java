package com.mywallet.network;

import java.util.List;
import java.util.Map;

public class ApiModels {

    public static class ApiResponse<T> {
        public boolean success;
        public String message;
        public String errorCode;
        public T data;
        public Map<String, String> errors;
        public String timestamp;
    }

    public static class RegisterRequest {
        public String username;
        public String email;
        public String password;
        public String fullName;

        public RegisterRequest(String username, String email, String password, String fullName) {
            this.username = username;
            this.email = email;
            this.password = password;
            this.fullName = fullName;
        }
    }

    public static class LoginRequest {
        public String identifier;
        public String password;

        public LoginRequest(String identifier, String password) {
            this.identifier = identifier;
            this.password = password;
        }
    }

    public static class OnboardingRequest {
        public String fullName;
        public String avatarUrl;
        public String defaultCurrency;
        public String appLanguage;
        public String voiceLanguage;
        public Boolean onboardingCompleted;
    }

    public static class UserDto {
        public long id;
        public String username;
        public String email;
        public String fullName;
        public String avatarUrl;
        public String defaultCurrency;
        public String appLanguage;
        public String voiceLanguage;
        public boolean onboardingCompleted;
        public String role;
    }

    public static class AuthPayload {
        public String accessToken;
        public String refreshToken;
        public long expiresIn;
        public UserDto user;
    }

    public static class TxSyncDto {
        public String id;
        public Long serverId;
        public String title;
        public String category;
        public String wallet;
        public String time;
        public String date;
        public long amount;
        public boolean hasReceiptPhoto;
        public double latitude;
        public double longitude;
        public String locationName;
        public String photoUri;
        public String note;
    }

    public static class BatchSyncRequest {
        public List<TxSyncDto> transactions;

        public BatchSyncRequest(List<TxSyncDto> transactions) {
            this.transactions = transactions;
        }
    }
}
