package com.example.simplenoteandroid;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.simplenoteandroid.utils.TokenManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity implements NotesAdapter.OnNoteClickListener {

    private static final String TAG = "MainActivity";
    private static final String BASE_URL = "http://10.0.2.2:8000";
    private static final String NOTES_API_URL = BASE_URL + "/api/notes/";
    private static final String FILTER_API_URL = BASE_URL + "/api/notes/filter";
    private static final String PREFS_NAME = "NoteAppPrefs";
    private static final String KEY_AUTH_TOKEN = "auth_token";

    // Views
    private TextInputEditText etSearch;
    private RecyclerView recyclerNotes;
    private LinearLayout layoutEmptyState;
    private FloatingActionButton fabAddNote;
    private BottomNavigationView bottomNavigation;

    // Data
    private NotesAdapter notesAdapter;
    private List<Note> notesList;
    private OkHttpClient client;
    private SharedPreferences sharedPreferences;
    private String authToken;
    private TokenManager tokenManager;

    // Search
    private Handler searchHandler = new Handler();
    private Runnable searchRunnable;
    private static final int SEARCH_DELAY = 500; // milliseconds

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        initData();
        initTokenManager();
        setupRecyclerView();
        setupClickListeners();
        setupSearchFunctionality();
        checkAuthentication();
    }

    private void initTokenManager() {
        tokenManager = new TokenManager(this);
    }

    private void initViews() {
        etSearch = findViewById(R.id.et_search);
        recyclerNotes = findViewById(R.id.recycler_notes);
        layoutEmptyState = findViewById(R.id.layout_empty_state);
        fabAddNote = findViewById(R.id.fab_add_note);
        bottomNavigation = findViewById(R.id.bottom_navigation);
    }

    private void initData() {
        client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();

        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        authToken = sharedPreferences.getString(KEY_AUTH_TOKEN, null);
        notesList = new ArrayList<>();
        notesAdapter = new NotesAdapter(notesList, this);
    }

    private void setupRecyclerView() {
        GridLayoutManager layoutManager = new GridLayoutManager(this, 2);
        recyclerNotes.setLayoutManager(layoutManager);
        recyclerNotes.setAdapter(notesAdapter);
    }

    private void setupClickListeners() {
        fabAddNote.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAddNoteActivity();
            }
        });

        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                // Already on home
                return true;
            } else if (itemId == R.id.nav_settings) {
                openSettingsActivity();
                return true;
            }
            return false;
        });

        // Set home as selected initially
        bottomNavigation.setSelectedItemId(R.id.nav_home);
    }

    private void setupSearchFunctionality() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // Cancel previous search
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }

                // Schedule new search
                searchRunnable = new Runnable() {
                    @Override
                    public void run() {
                        String query = s.toString().trim();
                        if (query.isEmpty()) {
                            loadNotes();
                        } else {
                            searchNotes(query);
                        }
                    }
                };

                searchHandler.postDelayed(searchRunnable, SEARCH_DELAY);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void checkAuthentication() {
        if (authToken == null || authToken.isEmpty()) {
            redirectToLogin();
        } else {
            loadNotes();
        }
    }

    private void loadNotes() {
        Log.d(TAG, "Loading notes...");

        Request request = new Request.Builder()
                .url(NOTES_API_URL)
                .addHeader("Authorization", "Bearer " + authToken)
                .addHeader("Accept", "application/json")
                .build();

        tokenManager.makeAuthenticatedRequest(request, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Failed to load notes", e);
                runOnUiThread(() -> {
                    showToast("Failed to load notes: " + e.getMessage());
                    showEmptyState();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body() != null ? response.body().string() : "";
                Log.d(TAG, "Notes response: " + response.code() + " - " + responseBody);

                runOnUiThread(() -> {
                    if (response.code() == 200) {
                        handleNotesResponse(responseBody);
                    } else if (response.code() == 401) {
                        showToast("Session expired. Please login again.");
                        redirectToLogin();
                    } else {
                        showToast("Failed to load notes");
                        showEmptyState();
                    }
                });
            }
        });
    }

    private void searchNotes(String query) {
        Log.d(TAG, "Searching notes with query: " + query);
        this.sendSearchRequest(query, "description");
    }

    private void sendSearchRequest(String query, String field) {
        String url = FILTER_API_URL + "?" + field + "=" + query;

        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer " + authToken)
                .addHeader("Accept", "application/json")
                .build();

        tokenManager.makeAuthenticatedRequest(request, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Failed to search notes", e);
                runOnUiThread(() -> {
                    showToast("Search failed: " + e.getMessage());
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body() != null ? response.body().string() : "";
                Log.d(TAG, "Search response: " + response.code() + " - " + responseBody);

                runOnUiThread(() -> {
                    if (response.code() == 200) {
                        handleNotesResponse(responseBody);
                    } else if (response.code() == 401) {
                        showToast("Session expired. Please login again.");
                        redirectToLogin();
                    } else {
                        showToast("Search failed");
                    }
                });
            }
        });
    }

    private void handleNotesResponse(String responseBody) {
        try {
            JSONObject jsonResponse = new JSONObject(responseBody);
            JSONArray resultsArray = jsonResponse.getJSONArray("results");

            notesList.clear();

            for (int i = 0; i < resultsArray.length(); i++) {
                JSONObject noteJson = resultsArray.getJSONObject(i);
                Note note = Note.fromJson(noteJson);
                notesList.add(note);
            }

            notesAdapter.notifyDataSetChanged();

            if (notesList.isEmpty()) {
                showEmptyState();
            } else {
                showNotesList();
            }

            Log.d(TAG, "Loaded " + notesList.size() + " notes");

        } catch (JSONException e) {
            Log.e(TAG, "Failed to parse notes response", e);
            showToast("Failed to parse notes data");
            showEmptyState();
        }
    }

    private void showEmptyState() {
        layoutEmptyState.setVisibility(View.VISIBLE);
        recyclerNotes.setVisibility(View.GONE);
    }

    private void showNotesList() {
        layoutEmptyState.setVisibility(View.GONE);
        recyclerNotes.setVisibility(View.VISIBLE);
    }

    private void openAddNoteActivity() {
        Intent intent = new Intent(MainActivity.this, AddNoteActivity.class);
        startActivity(intent);
    }

    private void openSettingsActivity() {
         Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
         startActivity(intent);
    }

    private void redirectToLogin() {
        this.deleteUserSession();
        Intent intent = new Intent(MainActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void deleteUserSession() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_AUTH_TOKEN, null);
        editor.apply();
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onNoteClick(Note note) {
        Intent intent = new Intent(MainActivity.this, AddNoteActivity.class);
        intent.putExtra("note_id", note.getId());
        intent.putExtra("title", note.getTitle());
        intent.putExtra("description", note.getDescription());
        intent.putExtra("created_at", note.getCreatedAt());
        intent.putExtra("updated_at", note.getUpdatedAt());
        startActivity(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh notes when returning to activity
        if (authToken != null) {
            loadNotes();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (client != null) {
            client.dispatcher().cancelAll();
        }
        if (searchHandler != null && searchRunnable != null) {
            searchHandler.removeCallbacks(searchRunnable);
        }
    }
}
