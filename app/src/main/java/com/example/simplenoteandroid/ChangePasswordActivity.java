package com.example.simplenoteandroid;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.simplenoteandroid.utils.TokenManager;
import com.google.android.material.textfield.TextInputEditText;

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

public class ChangePasswordActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "NoteAppPrefs";
    private static final String KEY_AUTH_TOKEN = "auth_token";

    private TextInputEditText etCurrentPassword, etNewPassword, etRetypePassword;
    private Button btnSubmitNewPassword;
    private LinearLayout layoutBack;
    private OkHttpClient client;
    private SharedPreferences sharedPreferences;
    private String authToken;
    private TokenManager tokenManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_password);

        initViews();
        initTokenManager();
        initClient();
        setupClickListeners();
    }

    private void initTokenManager() {
        tokenManager = new TokenManager(this);
    }

    private void initViews() {
        etCurrentPassword = findViewById(R.id.etCurrentPassword);
        etNewPassword = findViewById(R.id.etNewPassword);
        etRetypePassword = findViewById(R.id.etRetypePassword);
        btnSubmitNewPassword = findViewById(R.id.btnSubmitNewPassword);
        layoutBack = findViewById(R.id.layoutBack);
    }

    private void initClient() {
        client = new OkHttpClient();
        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        authToken = sharedPreferences.getString(KEY_AUTH_TOKEN, null);
    }

    private void setupClickListeners() {
        layoutBack.setOnClickListener(v -> finish());

        btnSubmitNewPassword.setOnClickListener(v -> {
            if (validateInputs()) {
                changePassword();
            }
        });
    }

    private boolean validateInputs() {
        String currentPassword = etCurrentPassword.getText().toString().trim();
        String newPassword = etNewPassword.getText().toString().trim();
        String retypePassword = etRetypePassword.getText().toString().trim();

        // Check if fields are empty
        if (TextUtils.isEmpty(currentPassword)) {
            etCurrentPassword.setError("Current password is required");
            etCurrentPassword.requestFocus();
            return false;
        }

        if (TextUtils.isEmpty(newPassword)) {
            etNewPassword.setError("New password is required");
            etNewPassword.requestFocus();
            return false;
        }

        if (TextUtils.isEmpty(retypePassword)) {
            etRetypePassword.setError("Please retype your new password");
            etRetypePassword.requestFocus();
            return false;
        }

        // Check password length
        if (newPassword.length() < 6) {
            etNewPassword.setError("Password should be at least 6 characters");
            etNewPassword.requestFocus();
            return false;
        }

        // Check if passwords match
        if (!newPassword.equals(retypePassword)) {
            etRetypePassword.setError("Passwords do not match");
            etRetypePassword.requestFocus();
            return false;
        }

        // Check if new password is different from current
        if (currentPassword.equals(newPassword)) {
            etNewPassword.setError("New password should be different from current password");
            etNewPassword.requestFocus();
            return false;
        }

        // Check password complexity (contains a-z, A-Z, 0-9)
        if (!isValidPassword(newPassword)) {
            etNewPassword.setError("Password should contain a-z, A-Z, 0-9");
            etNewPassword.requestFocus();
            return false;
        }

        return true;
    }

    private boolean isValidPassword(String password) {
        boolean hasLower = false;
        boolean hasUpper = false;
        boolean hasDigit = false;

        for (char c : password.toCharArray()) {
            if (Character.isLowerCase(c)) hasLower = true;
            if (Character.isUpperCase(c)) hasUpper = true;
            if (Character.isDigit(c)) hasDigit = true;
        }

        return hasLower && hasUpper && hasDigit;
    }

    private void changePassword() {
        String currentPassword = etCurrentPassword.getText().toString().trim();
        String newPassword = etNewPassword.getText().toString().trim();

        if (authToken == null) {
            Toast.makeText(this, "Authentication token not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Disable submit button to prevent double submission
        btnSubmitNewPassword.setEnabled(false);
        btnSubmitNewPassword.setText("Changing Password...");

        // Create JSON body
        JSONObject jsonBody = new JSONObject();
        try {
            jsonBody.put("old_password", currentPassword);
            jsonBody.put("new_password", newPassword);
        } catch (JSONException e) {
            Toast.makeText(this, "Error creating request", Toast.LENGTH_SHORT).show();
            resetSubmitButton();
            return;
        }

        MediaType JSON = MediaType.get("application/json; charset=utf-8");
        RequestBody body = RequestBody.create(jsonBody.toString(), JSON);

        Request request = new Request.Builder()
                .url("http://10.0.2.2:8000/api/auth/change-password/")
                .addHeader("Authorization", "Bearer " + authToken)
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();

        tokenManager.makeAuthenticatedRequest(request, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    Toast.makeText(ChangePasswordActivity.this,
                            "Network error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    resetSubmitButton();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();

                runOnUiThread(() -> {
                    if (response.isSuccessful()) {
                        Toast.makeText(ChangePasswordActivity.this,
                                "Password changed successfully!", Toast.LENGTH_SHORT).show();
                        finish(); // Go back to settings
                    } else {
                        handleErrorResponse(response.code(), responseBody);
                        resetSubmitButton();
                    }
                });
            }
        });
    }

    private void handleErrorResponse(int code, String responseBody) {
        String errorMessage = "Failed to change password";

        try {
            JSONObject errorJson = new JSONObject(responseBody);

            if (code == 400) {
                // Bad request - likely validation errors
                if (errorJson.has("old_password")) {
                    etCurrentPassword.setError("Invalid current password");
                    etCurrentPassword.requestFocus();
                    errorMessage = "Current password is incorrect";
                } else if (errorJson.has("new_password")) {
                    etNewPassword.setError("Invalid new password");
                    etNewPassword.requestFocus();
                    errorMessage = "New password doesn't meet requirements";
                } else if (errorJson.has("detail")) {
                    errorMessage = errorJson.getString("detail");
                }
            } else if (code == 401) {
                errorMessage = "Session expired. Please login again.";
                finish();
            } else if (errorJson.has("detail")) {
                errorMessage = errorJson.getString("detail");
            }
        } catch (JSONException e) {
            // Use default error message
        }

        Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show();
    }

    private void resetSubmitButton() {
        btnSubmitNewPassword.setEnabled(true);
        btnSubmitNewPassword.setText("Submit New Password");
    }
}
