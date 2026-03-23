package com.example.blockburst;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.Window;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.cardview.widget.CardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentReference;
import android.content.Intent;
import android.content.SharedPreferences;

public class SettingsDialog extends Dialog {
    private ImageButton soundToggle;
    private ImageButton bgmToggle;
    private CardView homeButton;
    private CardView retryButton;
    private ImageButton closeButton;
    private CardView profileButton;
    private CardView logoutButton;
    private CardView leaderboardButton;
    private OnHomeClickListener homeClickListener;
    private OnRetryClickListener retryClickListener;
    private Dialog loadingDialog;
    private ProfileDialog.OnProfileUpdateListener profileUpdateListener;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private DocumentReference userRef;

    public interface OnHomeClickListener {
        void onHomeClick();
    }

    public interface OnRetryClickListener {
        void onRetryClick();
    }

    public SettingsDialog(Context context, OnHomeClickListener homeListener, OnRetryClickListener retryListener, ProfileDialog.OnProfileUpdateListener profileListener) {
        super(context);
        this.homeClickListener = homeListener;
        this.retryClickListener = retryListener;
        this.profileUpdateListener = profileListener;
        
        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_settings);

        // Initialize views
        soundToggle = findViewById(R.id.soundToggle);
        bgmToggle = findViewById(R.id.bgmToggle);
        homeButton = findViewById(R.id.homeButton);
        retryButton = findViewById(R.id.retryButton);
        closeButton = findViewById(R.id.closeButton);
        profileButton = findViewById(R.id.profileButton);
        logoutButton = findViewById(R.id.logoutButton);
        leaderboardButton = findViewById(R.id.leaderboardButton);

        // Set click listeners
        closeButton.setOnClickListener(v -> dismiss());
        
        soundToggle.setOnClickListener(v -> toggleSound());
        bgmToggle.setOnClickListener(v -> toggleBGM());
        
        profileButton.setOnClickListener(v -> showProfileDialog());
        
        leaderboardButton.setOnClickListener(v -> {
            Intent intent = new Intent(getContext(), LeaderboardActivity.class);
            getContext().startActivity(intent);
            dismiss();
        });
        
        logoutButton.setOnClickListener(v -> handleLogout());
        
        if (retryClickListener != null) {
            retryButton.setOnClickListener(v -> {
                retryClickListener.onRetryClick();
                dismiss();
            });
        }
        
        if (homeClickListener != null) {
            homeButton.setOnClickListener(v -> {
                homeClickListener.onHomeClick();
                dismiss();
            });
        }

        // Load and apply current settings
        loadSettings();
        updateSoundIcon(soundToggle);
        updateBGMIcon(bgmToggle);
    }

    private void updateSoundToggle(boolean enabled) {
        soundToggle.setImageResource(enabled ? 
            android.R.drawable.ic_lock_silent_mode_off : 
            android.R.drawable.ic_lock_silent_mode);
    }

    private void updateBgmToggle(boolean enabled) {
        bgmToggle.setImageResource(enabled ? 
            android.R.drawable.ic_lock_silent_mode_off : 
            android.R.drawable.ic_lock_silent_mode);
    }

    public static boolean isSoundEnabled(Context context) {
        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() != null) {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            DocumentReference userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
            try {
                return userRef.get().getResult().getBoolean("soundEnabled");
            } catch (Exception e) {
                return true; // Default to true if there's an error
            }
        }
        return true; // Default to true if not logged in
    }

    public static boolean isBgmEnabled(Context context) {
        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() != null) {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            DocumentReference userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
            try {
                return userRef.get().getResult().getBoolean("bgmEnabled");
            } catch (Exception e) {
                return true; // Default to true if there's an error
            }
        }
        return true; // Default to true if not logged in
    }

    private void showLoadingDialog() {
        if (loadingDialog == null) {
            loadingDialog = new Dialog(getContext());
            loadingDialog.setContentView(R.layout.dialog_loading);
            loadingDialog.setCancelable(false);
        }
        loadingDialog.show();
    }

    private void hideLoadingDialog() {
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }

    private void loadSettings() {
        if (userRef != null) {
            userRef.get().addOnSuccessListener(document -> {
                if (document.exists()) {
                    Boolean isSoundEnabled = document.getBoolean("soundEnabled");
                    Boolean isBgmEnabled = document.getBoolean("bgmEnabled");
                    
                    // Set initial toggle states with default values if not set
                    updateSoundToggle(isSoundEnabled != null ? isSoundEnabled : true);
                    updateBgmToggle(isBgmEnabled != null ? isBgmEnabled : true);
                }
            });
        }
    }

    private void toggleSound() {
        if (userRef != null) {
            userRef.get().addOnSuccessListener(document -> {
                boolean newState = !(document.getBoolean("soundEnabled") != null ? 
                    document.getBoolean("soundEnabled") : true);
                userRef.update("soundEnabled", newState)
                    .addOnSuccessListener(aVoid -> updateSoundToggle(newState));
            });
        }
    }

    private void toggleBGM() {
        if (userRef != null) {
            userRef.get().addOnSuccessListener(document -> {
                boolean newState = !(document.getBoolean("bgmEnabled") != null ? 
                    document.getBoolean("bgmEnabled") : true);
                userRef.update("bgmEnabled", newState)
                    .addOnSuccessListener(aVoid -> {
                        updateBgmToggle(newState);
                        // Start or stop background music service
                        Intent intent = new Intent(getContext(), BackgroundMusicService.class);
                        intent.setAction(newState ? "PLAY" : "PAUSE");
                        getContext().startService(intent);
                    });
            });
        } else {
            // Handle non-logged in state
            SharedPreferences prefs = getContext().getSharedPreferences("game_settings", Context.MODE_PRIVATE);
            boolean newState = !prefs.getBoolean("bgmEnabled", true);
            prefs.edit().putBoolean("bgmEnabled", newState).apply();
            updateBgmToggle(newState);
            // Start or stop background music service
            Intent intent = new Intent(getContext(), BackgroundMusicService.class);
            intent.setAction(newState ? "PLAY" : "PAUSE");
            getContext().startService(intent);
        }
    }

    private void showProfileDialog() {
        ProfileDialog profileDialog = new ProfileDialog(getContext(), profileUpdateListener);
        profileDialog.show();
    }

    private void handleLogout() {
        showLoadingDialog();
        FirebaseAuth.getInstance().signOut();
        getContext().startActivity(new Intent(getContext(), LoginActivity.class));
        dismiss();
        if (getContext() instanceof android.app.Activity) {
            ((android.app.Activity) getContext()).finish();
        }
        hideLoadingDialog();
    }

    private void updateSoundIcon(ImageButton button) {
        if (userRef != null) {
            userRef.get().addOnSuccessListener(document -> {
                boolean isSoundEnabled = document.getBoolean("soundEnabled") != null ? 
                    document.getBoolean("soundEnabled") : true;
                updateSoundToggle(isSoundEnabled);
            });
        }
    }

    private void updateBGMIcon(ImageButton button) {
        if (userRef != null) {
            userRef.get().addOnSuccessListener(document -> {
                boolean isBgmEnabled = document.getBoolean("bgmEnabled") != null ? 
                    document.getBoolean("bgmEnabled") : true;
                updateBgmToggle(isBgmEnabled);
            });
        }
    }
} 