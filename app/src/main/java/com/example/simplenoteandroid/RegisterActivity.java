package com.example.simplenoteandroid;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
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

public class RegisterActivity extends AppCompatActivity {

    private TextInputEditText etFirstName, etLastName, etUsername, etEmail, etPassword, etRetypePassword;
    private TextInputLayout tilFirstName, tilLastName, tilUsername, tilEmail, tilPassword, tilRetypePassword;
    private MaterialButton btnRegister;
    private TextView tvLogin;
    private LinearLayout llBackToLogin;

    private OkHttpClient client;

    private static final String REGISTER_API_URL = "http://10.0.2.2:8000/api/auth/register/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        initViews();
        initOkHttp();
        setupClickListeners();
    }

    private void initViews() {
        etFirstName = findViewById(R.id.et_first_name);
        etLastName = findViewById(R.id.et_last_name);
        etUsername = findViewById(R.id.et_username);
        etEmail = findViewById(R.id.et_username_login);
        etPassword = findViewById(R.id.et_password);
        etRetypePassword = findViewById(R.id.et_retype_password);

        tilFirstName = findViewById(R.id.til_first_name);
        tilLastName = findViewById(R.id.til_last_name);
        tilUsername = findViewById(R.id.til_username);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        tilRetypePassword = findViewById(R.id.til_retype_password);

        btnRegister = findViewById(R.id.btn_register);
        tvLogin = findViewById(R.id.tv_login);
        llBackToLogin = findViewById(R.id.ll_back_to_login);
    }

    private void initOkHttp() {
        client = new OkHttpClient();
    }

    private void setupClickListeners() {
        btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptRegister();
            }
        });

        tvLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish(); // Go back to login activity
            }
        });

        llBackToLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish(); // Go back to login activity
            }
        });
    }

    private void attemptRegister() {
        // Clear previous errors
        clearAllErrors();

        String firstName = etFirstName.getText().toString().trim();
        String lastName = etLastName.getText().toString().trim();
        String username = etUsername.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String retypePassword = etRetypePassword.getText().toString().trim();

        // Validate input
        if (!validateInput(firstName, lastName, username, email, password, retypePassword)) {
            return;
        }

        // Show loading state
        setLoadingState(true);

        // Make API request
        performRegisterRequest(firstName, lastName, username, email, password);
    }

    private void clearAllErrors() {
        tilFirstName.setError(null);
        tilLastName.setError(null);
        tilUsername.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilRetypePassword.setError(null);
    }

    private boolean validateInput(String firstName, String lastName, String username,
                                  String email, String password, String retypePassword) {
        boolean isValid = true;

        if (TextUtils.isEmpty(firstName)) {
            tilFirstName.setError("First name is required");
            isValid = false;
        } else if (firstName.length() < 2) {
            tilFirstName.setError("First name must be at least 2 characters");
            isValid = false;
        }

        if (TextUtils.isEmpty(lastName)) {
            tilLastName.setError("Last name is required");
            isValid = false;
        } else if (lastName.length() < 2) {
            tilLastName.setError("Last name must be at least 2 characters");
            isValid = false;
        }

        if (TextUtils.isEmpty(username)) {
            tilUsername.setError("Username is required");
            isValid = false;
        } else if (username.length() < 3) {
            tilUsername.setError("Username must be at least 3 characters");
            isValid = false;
        } else if (!username.matches("^[a-zA-Z0-9@._-]+$")) {
            tilUsername.setError("Username can only contain letters, numbers, @, ., _, -");
            isValid = false;
        }

        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Email is required");
            isValid = false;
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Please enter a valid email address");
            isValid = false;
        }

        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("Password is required");
            isValid = false;
        } else if (password.length() < 8) {
            tilPassword.setError("Password must be at least 8 characters");
            isValid = false;
        } else if (!password.matches(".*[A-Z].*")) {
            tilPassword.setError("Password must contain at least one uppercase letter");
            isValid = false;
        } else if (!password.matches(".*[a-z].*")) {
            tilPassword.setError("Password must contain at least one lowercase letter");
            isValid = false;
        } else if (!password.matches(".*\\d.*")) {
            tilPassword.setError("Password must contain at least one number");
            isValid = false;
        }

        if (TextUtils.isEmpty(retypePassword)) {
            tilRetypePassword.setError("Please confirm your password");
            isValid = false;
        } else if (!password.equals(retypePassword)) {
            tilRetypePassword.setError("Passwords do not match");
            isValid = false;
        }

        return isValid;
    }

    private void performRegisterRequest(String firstName, String lastName, String username,
                                        String email, String password) {
        try {
            // Create JSON request body
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("first_name", firstName);
            jsonBody.put("last_name", lastName);
            jsonBody.put("username", username);
            jsonBody.put("email", email);
            jsonBody.put("password", password);

            MediaType JSON = MediaType.get("application/json; charset=utf-8");
            RequestBody body = RequestBody.create(jsonBody.toString(), JSON);

            Request request = new Request.Builder()
                    .url(REGISTER_API_URL)
                    .post(body)
                    .addHeader("Content-Type", "application/json")
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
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
                            handleRegisterResponse(response.code(), responseBody);
                        }
                    });
                }
            });

        } catch (JSONException e) {
            setLoadingState(false);
            showToast("Error creating request");
        }
    }

    private void handleRegisterResponse(int statusCode, String responseBody) {
        try {
            JSONObject jsonResponse = new JSONObject(responseBody);

            if (statusCode == 201 || statusCode == 200) {
                // Registration successfu
                    navigateToLoginActivity();

            } else if (statusCode == 422) {
                // Validation errors
                handleValidationErrors(jsonResponse);

            } else if (statusCode == 409) {
                // Conflict - user already exists
                String errorMessage = jsonResponse.optString("message", "User already exists");
                showToast(errorMessage);

            } else {
                // Other errors
                String errorMessage = jsonResponse.optString("message", "Registration failed. Please try again.");
                showToast(errorMessage);
            }

        } catch (JSONException e) {
            showToast("Error parsing server response");
        }
    }

    private void handleValidationErrors(JSONObject jsonResponse) {
        try {
            JSONObject errors = jsonResponse.optJSONObject("errors");
            if (errors != null) {
                if (errors.has("first_name")) {
                    tilFirstName.setError(errors.getJSONArray("first_name").getString(0));
                }
                if (errors.has("last_name")) {
                    tilLastName.setError(errors.getJSONArray("last_name").getString(0));
                }
                if (errors.has("username")) {
                    tilUsername.setError(errors.getJSONArray("username").getString(0));
                }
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

    private void setLoadingState(boolean isLoading) {
        btnRegister.setEnabled(!isLoading);
        btnRegister.setText(isLoading ? "Creating Account..." : "Register");

        // Disable all input fields during loading
        etFirstName.setEnabled(!isLoading);
        etLastName.setEnabled(!isLoading);
        etUsername.setEnabled(!isLoading);
        etEmail.setEnabled(!isLoading);
        etPassword.setEnabled(!isLoading);
        etRetypePassword.setEnabled(!isLoading);
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void navigateToLoginActivity() {
        Intent intent = new Intent(RegisterActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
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
