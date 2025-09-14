package com.example.simplenoteandroid;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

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

public class LoginActivity extends AppCompatActivity {

    private TextInputEditText etUsername, etPassword;
    private TextInputLayout tilEmail, tilPassword;
    private MaterialButton btnLogin;
    private TextView tvRegister;

    private OkHttpClient client;
    private SharedPreferences sharedPreferences;

    private static final String LOGIN_API_URL = "http://10.0.2.2:8000/api/auth/token/";
    private static final String PREFS_NAME = "NoteAppPrefs";
    private static final String KEY_AUTH_TOKEN = "auth_token";
    private static final String KEY_USER_EMAIL = "user_email";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        initViews();
        initOkHttp();
        initSharedPreferences();
        setupClickListeners();
        checkExistingLogin();
    }

    private void initViews() {
        etUsername = findViewById(R.id.et_username_login);
        etPassword = findViewById(R.id.et_password);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        btnLogin = findViewById(R.id.btn_login);
        tvRegister = findViewById(R.id.tv_register);
    }

    private void initOkHttp() {
        client = new OkHttpClient();
    }

    private void initSharedPreferences() {
        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    }

    private void setupClickListeners() {
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptLogin();
            }
        });

        tvRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openRegisterActivity();
            }
        });
    }

    private void checkExistingLogin() {
        String authToken = sharedPreferences.getString(KEY_AUTH_TOKEN, null);
        if (authToken != null && !authToken.isEmpty()) {
            // User is already logged in, redirect to main activity
            navigateToMainActivity();
        }
    }

    private void attemptLogin() {
        // Clear previous errors
        tilEmail.setError(null);
        tilPassword.setError(null);

        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        // Validate input
        if (!validateInput(username, password)) {
            return;
        }

        // Show loading state
        setLoadingState(true);

        // Make API request
        performLoginRequest(username, password);
    }

    private boolean validateInput(String email, String password) {
        boolean isValid = true;

        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Username is required");
            isValid = false;
        }

        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("Password is required");
            isValid = false;
        } else if (password.length() < 6) {
            tilPassword.setError("Password must be at least 6 characters");
            isValid = false;
        }

        return isValid;
    }

    private void performLoginRequest(String username, String password) {
        try {
            // Create JSON request body
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("username", username);
            jsonBody.put("password", password);

            MediaType JSON = MediaType.get("application/json; charset=utf-8");
            RequestBody body = RequestBody.create(jsonBody.toString(), JSON);

            Request request = new Request.Builder()
                    .url(LOGIN_API_URL)
                    .post(body)
                    .addHeader("Content-Type", "application/json")
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            e.printStackTrace();
                            setLoadingState(false);
                            showToast("Network error. Please check your connection.");
                        }
                    });
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    final String responseBody = response.body().string();

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setLoadingState(false);
                            handleLoginResponse(response.code(), responseBody);
                        }
                    });
                }
            });

        } catch (JSONException e) {
            setLoadingState(false);
            showToast("Error creating request");
        }
    }

    private void handleLoginResponse(int statusCode, String responseBody) {
        try {
            JSONObject jsonResponse = new JSONObject(responseBody);

            if (statusCode == 200) {
                // Login successful
//                String accessToken = jsonResponse.optString("access", "");
//                String refreshToken = jsonResponse.optString("refresh", "");
//
//                if (!accessToken.isEmpty()) {
//                    saveUserSession(accessToken, refreshToken);
//                    showToast("Login Successful");
//                    navigateToMainActivity();
//                } else {
//                    showToast("Login failed: Invalid response from server");
//                }
                this.handleLoginSuccess(responseBody);

            } else if (statusCode == 401) {
                // Invalid credentials
                String errorMessage = jsonResponse.optString("message", "Invalid email or password");
                showToast(errorMessage);

            } else if (statusCode == 422) {
                // Validation errors
                handleValidationErrors(jsonResponse);

            } else {
                // Other errors
                String errorMessage = jsonResponse.optString("message", "Login failed. Please try again.");
                showToast(errorMessage);
            }

        } catch (JSONException e) {
            showToast("Error parsing server response");
        }
    }

    private void handleLoginSuccess(String responseBody) {
        try {
            JSONObject jsonResponse = new JSONObject(responseBody);
            String accessToken = jsonResponse.getString("access");
            String refreshToken = jsonResponse.getString("refresh"); // Add this line

            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putString("auth_token", accessToken);
            editor.putString("refresh_token", refreshToken); // Store refresh token
            editor.apply();

            // Navigate to MainActivity
            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
            startActivity(intent);
            finish();

        } catch (JSONException e) {
            Toast.makeText(this, "Error parsing login response", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleValidationErrors(JSONObject jsonResponse) {
        try {
            JSONObject errors = jsonResponse.optJSONObject("errors");
            if (errors != null) {
                if (errors.has("email")) {
                    tilEmail.setError(errors.getJSONArray("email").getString(0));
                }
                if (errors.has("password")) {
                    tilPassword.setError(errors.getJSONArray("password").getString(0));
                }
            }
        } catch (JSONException e) {
            showToast("Validation error occurred");
        }
    }

    private void saveUserSession(String authToken, String userEmail) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_AUTH_TOKEN, authToken);
        editor.putString(KEY_USER_EMAIL, userEmail);
        editor.apply();
    }

    private void setLoadingState(boolean isLoading) {
        btnLogin.setEnabled(!isLoading);
        btnLogin.setText(isLoading ? "Logging in..." : "Login");

        // Optionally disable input fields during loading
        etUsername.setEnabled(!isLoading);
        etPassword.setEnabled(!isLoading);
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void openRegisterActivity() {
        Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
        startActivity(intent);
    }

    private void navigateToMainActivity() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Cancel any pending requests
        if (client != null) {
            client.dispatcher().cancelAll();
        }
    }
}
