package com.example.simplenoteandroid;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.simplenoteandroid.utils.TokenManager;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class AddNoteActivity extends AppCompatActivity {

    private static final String TAG = "AddNoteActivity";

    // UI Components
    private ImageButton btnBack, btnDelete, btnSaveDelete;
    private TextView tvBack, tvLastEdited;
    private EditText etTitle, etDescription;

    // Network and Data
    private OkHttpClient client;
    private SharedPreferences sharedPreferences;

    // Note data
    private boolean isEditMode = false;
    private int noteId = -1;
    private String originalTitle = "";
    private String originalDescription = "";

    // API URLs
    private static final String BASE_URL = "http://10.0.2.2:8000";
    private static final String NOTES_API_URL = BASE_URL + "/api/notes/";

    // SharedPreferences
    private static final String PREFS_NAME = "NoteAppPrefs";
    private static final String KEY_AUTH_TOKEN = "auth_token";

    // Auto-save variables
    private boolean hasUnsavedChanges = false;
    private static final int AUTO_SAVE_DELAY = 2000; // 2 seconds
    private Runnable autoSaveRunnable;
    private android.os.Handler autoSaveHandler;
    private TokenManager tokenManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_note);

        initViews();
        initTokenManager();
        initNetwork();
        setupClickListeners();
        setupTextWatchers();
        loadNoteData();
        setupAutoSave();
    }

    private void initTokenManager() {
        tokenManager = new TokenManager(this);
    }

    private void initViews() {
        btnBack = findViewById(R.id.btn_back);
        btnDelete = findViewById(R.id.btn_delete);
        btnSaveDelete = findViewById(R.id.btn_save_delete);
        tvBack = findViewById(R.id.tv_back);
        tvLastEdited = findViewById(R.id.tv_last_edited);
        etTitle = findViewById(R.id.et_title);
        etDescription = findViewById(R.id.et_description);
    }

    private void initNetwork() {
        client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();

        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    }

    private void setupClickListeners() {
        // Back button functionality
        View.OnClickListener backClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleBackPress();
            }
        };
        btnBack.setOnClickListener(backClickListener);
        tvBack.setOnClickListener(backClickListener);

        // Delete button (top bar)
        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDeleteConfirmation();
            }
        });

        // Save/Delete button (bottom bar)
        btnSaveDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isEditMode) {
                    showDeleteConfirmation();
                } else {
                    saveNote();
                }
            }
        });
    }

    private void setupTextWatchers() {
        TextWatcher textWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                hasUnsavedChanges = true;
                updateLastEditedTime();
                scheduleAutoSave();
            }
        };

        etTitle.addTextChangedListener(textWatcher);
        etDescription.addTextChangedListener(textWatcher);
    }

    private void setupAutoSave() {
        autoSaveHandler = new android.os.Handler();
        autoSaveRunnable = new Runnable() {
            @Override
            public void run() {
                if (hasUnsavedChanges && isEditMode) {
                    saveNote();
                }
            }
        };
    }

    private void scheduleAutoSave() {
        if (autoSaveHandler != null && autoSaveRunnable != null) {
            autoSaveHandler.removeCallbacks(autoSaveRunnable);
            autoSaveHandler.postDelayed(autoSaveRunnable, AUTO_SAVE_DELAY);
        }
    }

    private void loadNoteData() {
        Intent intent = getIntent();

        if (intent.hasExtra("note_id")) {
            // Edit mode
            isEditMode = true;
            noteId = intent.getIntExtra("note_id", -1);
            originalTitle = intent.getStringExtra("title");
            originalDescription = intent.getStringExtra("description");
            String createdAt = intent.getStringExtra("created_at");
            String updatedAt = intent.getStringExtra("updated_at");

            etTitle.setText(originalTitle);
            etDescription.setText(originalDescription);

            // Show delete button in top bar
            btnDelete.setVisibility(View.VISIBLE);

            // Update last edited time
            updateLastEditedTimeFromString(updatedAt != null ? updatedAt : createdAt);

        } else {
            // Create mode
            isEditMode = false;
            etTitle.setText("");
            etDescription.setText("");
            btnDelete.setVisibility(View.GONE);
            updateLastEditedTime();
        }
    }

    private void updateLastEditedTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String currentTime = sdf.format(new Date());
        tvLastEdited.setText("Last edited on " + currentTime);
    }

    private void updateLastEditedTimeFromString(String dateTimeString) {
        try {
            // Parse the ISO datetime string and format it
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault());
            SimpleDateFormat outputFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
            Date date = inputFormat.parse(dateTimeString);
            if (date != null) {
                String formattedTime = outputFormat.format(date);
                tvLastEdited.setText("Last edited on " + formattedTime);
            }
        } catch (Exception e) {
            updateLastEditedTime(); // Fallback to current time
        }
    }

    private void saveNote() {
        String title = etTitle.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        if (title.isEmpty()) {
            Toast.makeText(this, "Please enter a title", Toast.LENGTH_SHORT).show();
            etTitle.requestFocus();
            return;
        }

        if (isEditMode) {
            updateNote(title, description);
        } else {
            createNote(title, description);
        }
    }

    private void createNote(String title, String description) {
        String authToken = sharedPreferences.getString(KEY_AUTH_TOKEN, "");

        try {
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("title", title);
            jsonBody.put("description", description);

            MediaType JSON = MediaType.get("application/json; charset=utf-8");
            RequestBody body = RequestBody.create(jsonBody.toString(), JSON);

            Request request = new Request.Builder()
                    .url(NOTES_API_URL)
                    .post(body)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .addHeader("Authorization", "Bearer " + authToken)
                    .build();

            Log.d(TAG, "Creating note: " + jsonBody.toString());

            tokenManager.makeAuthenticatedRequest(request, new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Create note request failed", e);
                    runOnUiThread(() -> {
                        Toast.makeText(AddNoteActivity.this,
                                "Failed to create note: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();
                    });
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    final String responseBody = response.body() != null ? response.body().string() : "";
                    final int statusCode = response.code();

                    Log.d(TAG, "Create note response: " + statusCode + " - " + responseBody);

                    runOnUiThread(() -> {
                        if (statusCode == 201 || statusCode == 200) {
                            hasUnsavedChanges = false;
                            Toast.makeText(AddNoteActivity.this, "Note created successfully", Toast.LENGTH_SHORT).show();

                            try {
                                JSONObject responseJson = new JSONObject(responseBody);
                                // Switch to edit mode with the new note data
                                isEditMode = true;
                                noteId = responseJson.getInt("id");
                                btnDelete.setVisibility(View.VISIBLE);

                            } catch (JSONException e) {
                                Log.e(TAG, "Error parsing create response", e);
                            }

                        } else {
                            Toast.makeText(AddNoteActivity.this,
                                    "Failed to create note. Status: " + statusCode,
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });

        } catch (JSONException e) {
            Log.e(TAG, "Error creating JSON", e);
            Toast.makeText(this, "Error creating note request", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateNote(String title, String description) {
        String authToken = sharedPreferences.getString(KEY_AUTH_TOKEN, "");

        try {
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("title", title);
            jsonBody.put("description", description);

            MediaType JSON = MediaType.get("application/json; charset=utf-8");
            RequestBody body = RequestBody.create(jsonBody.toString(), JSON);

            Request request = new Request.Builder()
                    .url(NOTES_API_URL + noteId + "/")
                    .put(body)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .addHeader("Authorization", "Bearer " + authToken)
                    .build();

            Log.d(TAG, "Updating note " + noteId + ": " + jsonBody.toString());

            tokenManager.makeAuthenticatedRequest(request, new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Update note request failed", e);
                    runOnUiThread(() -> {
                        Toast.makeText(AddNoteActivity.this,
                                "Failed to update note: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();
                    });
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    final String responseBody = response.body() != null ? response.body().string() : "";
                    final int statusCode = response.code();

                    Log.d(TAG, "Update note response: " + statusCode + " - " + responseBody);

                    runOnUiThread(() -> {
                        if (statusCode == 200) {
                            hasUnsavedChanges = false;
                            originalTitle = title;
                            originalDescription = description;
                            updateLastEditedTime();
                            // Don't show toast for auto-saves to avoid spam
                        } else {
                            Toast.makeText(AddNoteActivity.this,
                                    "Failed to update note. Status: " + statusCode,
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });

        } catch (JSONException e) {
            Log.e(TAG, "Error creating JSON", e);
            Toast.makeText(this, "Error creating update request", Toast.LENGTH_SHORT).show();
        }
    }

    private void deleteNote() {
        String authToken = sharedPreferences.getString(KEY_AUTH_TOKEN, "");

        Request request = new Request.Builder()
                .url(NOTES_API_URL + noteId + "/")
                .delete()
                .addHeader("Authorization", "Bearer " + authToken)
                .build();

        Log.d(TAG, "Deleting note " + noteId);

        tokenManager.makeAuthenticatedRequest(request, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Delete note request failed", e);
                runOnUiThread(() -> {
                    Toast.makeText(AddNoteActivity.this,
                            "Failed to delete note: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                final int statusCode = response.code();

                Log.d(TAG, "Delete note response: " + statusCode);

                runOnUiThread(() -> {
                    if (statusCode == 204 || statusCode == 200) {
                        Toast.makeText(AddNoteActivity.this, "Note deleted successfully", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(AddNoteActivity.this,
                                "Failed to delete note. Status: " + statusCode,
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void showDeleteConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Note")
                .setMessage("Are you sure you want to delete this note? This action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> deleteNote())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void handleBackPress() {
        if (hasUnsavedChanges) {
            new AlertDialog.Builder(this)
                    .setTitle("Unsaved Changes")
                    .setMessage("You have unsaved changes. Do you want to save before leaving?")
                    .setPositiveButton("Save", (dialog, which) -> {
                        saveNote();
                        finish();
                    })
                    .setNegativeButton("Discard", (dialog, which) -> finish())
                    .setNeutralButton("Cancel", null)
                    .show();
        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        handleBackPress();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (hasUnsavedChanges && isEditMode) {
            saveNote();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (client != null) {
            client.dispatcher().cancelAll();
        }
        if (autoSaveHandler != null && autoSaveRunnable != null) {
            autoSaveHandler.removeCallbacks(autoSaveRunnable);
        }
    }
}
