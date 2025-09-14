package com.example.simplenoteandroid;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.simplenoteandroid.utils.TokenManager;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class SettingsActivity extends AppCompatActivity {

    private TextView tvUserName, tvUserEmail;
    private ImageButton btnBack;
    private LinearLayout layoutChangePassword, layoutLogOut;
    private OkHttpClient client;
    private SharedPreferences sharedPreferences;
    private String authToken;
    private TokenManager tokenManager;

    private static final String PREFS_NAME = "NoteAppPrefs";
    private static final String KEY_AUTH_TOKEN = "auth_token";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        initViews();
        initClient();
        setupClickListeners();
        initTokenManager();
        fetchUserInfo();
    }

    private void initTokenManager() {
        tokenManager = new TokenManager(this);
    }

    private void initViews() {
        tvUserName = findViewById(R.id.tvUserName);
        tvUserEmail = findViewById(R.id.tvUserEmail);
        btnBack = findViewById(R.id.btnBack);
        layoutChangePassword = findViewById(R.id.layoutChangePassword);
        layoutLogOut = findViewById(R.id.layoutLogOut);
    }

    private void initClient() {
        client = new OkHttpClient();
        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        authToken = sharedPreferences.getString(KEY_AUTH_TOKEN, null);
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> finish());

        layoutChangePassword.setOnClickListener(v -> {
            // Navigate to ChangePasswordActivity
            Intent intent = new Intent(SettingsActivity.this, ChangePasswordActivity.class);
            startActivity(intent);
        });

        layoutLogOut.setOnClickListener(v -> showLogOutDialog());
    }

    private void fetchUserInfo() {
        if (authToken == null) {
            Toast.makeText(this, "Authentication token not found", Toast.LENGTH_SHORT).show();
            redirectToLogin();
            return;
        }

        Request request = new Request.Builder()
                .url("http://10.0.2.2:8000/api/auth/userinfo/")
                .addHeader("Authorization", "Bearer " + authToken)
                .get()
                .build();

        tokenManager.makeAuthenticatedRequest(request, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    Toast.makeText(SettingsActivity.this,
                            "Network error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    tvUserName.setText("Error loading name");
                    tvUserEmail.setText("Error loading email");
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();

                runOnUiThread(() -> {
                    if (response.isSuccessful()) {
                        try {
                            JSONObject jsonResponse = new JSONObject(responseBody);

                            String firstName = jsonResponse.optString("first_name", "");
                            String lastName = jsonResponse.optString("last_name", "");
                            String username = jsonResponse.optString("username", "");
                            String email = jsonResponse.optString("email", "");

                            // Construct full name
                            String fullName;
                            if (!firstName.isEmpty() && !lastName.isEmpty()) {
                                fullName = firstName + " " + lastName;
                            } else if (!firstName.isEmpty()) {
                                fullName = firstName;
                            } else if (!lastName.isEmpty()) {
                                fullName = lastName;
                            } else {
                                fullName = username;
                            }

                            tvUserName.setText(fullName);
                            tvUserEmail.setText(email);

                        } catch (JSONException e) {
                            Toast.makeText(SettingsActivity.this,
                                    "Error parsing user data", Toast.LENGTH_SHORT).show();
                            tvUserName.setText("Error loading name");
                            tvUserEmail.setText("Error loading email");
                        }
                    } else {
                        if (response.code() == 401) {
                            Toast.makeText(SettingsActivity.this,
                                    "Session expired. Please login again.", Toast.LENGTH_SHORT).show();
                            redirectToLogin();
                        } else {
                            Toast.makeText(SettingsActivity.this,
                                    "Error: " + response.code(), Toast.LENGTH_SHORT).show();
                            tvUserName.setText("Error loading name");
                            tvUserEmail.setText("Error loading email");
                        }
                    }
                });
            }
        });
    }

    private void showLogOutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log Out", (dialog, which) -> performLogOut())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performLogOut() {
        // Clear all user data from SharedPreferences
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.clear();
        editor.apply();

        // Show success message
        Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();

        // Redirect to login
        redirectToLogin();
    }

    private void redirectToLogin() {
        Intent intent = new Intent(SettingsActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
