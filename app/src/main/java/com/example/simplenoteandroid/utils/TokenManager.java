package com.example.simplenoteandroid.utils;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import com.example.simplenoteandroid.LoginActivity;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class TokenManager {

    private Context context;
    private SharedPreferences sharedPreferences;
    private OkHttpClient client;

    public interface TokenRefreshCallback {
        void onTokenRefreshed(String newAccessToken);
        void onTokenRefreshFailed();
    }

    public TokenManager(Context context) {
        this.context = context;
        this.sharedPreferences = context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE);
        this.client = new OkHttpClient();
    }

    public void refreshToken(TokenRefreshCallback callback) {
        String refreshToken = sharedPreferences.getString("refresh_token", null);

        if (refreshToken == null) {
            callback.onTokenRefreshFailed();
            redirectToLogin();
            return;
        }

        JSONObject jsonBody = new JSONObject();
        try {
            jsonBody.put("refresh", refreshToken);
        } catch (JSONException e) {
            callback.onTokenRefreshFailed();
            return;
        }

        MediaType JSON = MediaType.get("application/json; charset=utf-8");
        RequestBody body = RequestBody.create(jsonBody.toString(), JSON);

        Request request = new Request.Builder()
                .url("http://10.0.2.2:8000/api/auth/token/refresh/")
                .post(body)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onTokenRefreshFailed();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();

                if (response.isSuccessful()) {
                    try {
                        JSONObject jsonResponse = new JSONObject(responseBody);
                        String newAccessToken = jsonResponse.getString("access");

                        // Store new access token
                        SharedPreferences.Editor editor = sharedPreferences.edit();
                        editor.putString("auth_token", newAccessToken);
                        editor.apply();

                        callback.onTokenRefreshed(newAccessToken);

                    } catch (JSONException e) {
                        callback.onTokenRefreshFailed();
                    }
                } else {
                    // Refresh token is also expired or invalid
                    callback.onTokenRefreshFailed();
                    redirectToLogin();
                }
            }
        });
    }

    public void makeAuthenticatedRequest(Request originalRequest, Callback originalCallback) {
        // First, try the original request
        client.newCall(originalRequest).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                originalCallback.onFailure(call, e);
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.code() == 401) {
                    // Token might be expired, try to refresh
                    refreshToken(new TokenRefreshCallback() {
                        @Override
                        public void onTokenRefreshed(String newAccessToken) {
                            // Retry original request with new token
                            Request newRequest = originalRequest.newBuilder()
                                    .header("Authorization", "Bearer " + newAccessToken)
                                    .build();

                            client.newCall(newRequest).enqueue(originalCallback);
                        }

                        @Override
                        public void onTokenRefreshFailed() {
                            // Return the original 401 response
                            try {
                                originalCallback.onResponse(call, response);
                            } catch (IOException e) {
                                e.printStackTrace();
                            }
                        }
                    });
                } else {
                    originalCallback.onResponse(call, response);
                }
            }
        });
    }

    private void redirectToLogin() {
        // Clear all stored data
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.clear();
        editor.apply();

        // Redirect to login
        Intent intent = new Intent(context, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(intent);
    }
}
