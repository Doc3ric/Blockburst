package com.example.blockburst;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import android.widget.ImageButton;
import com.google.android.material.imageview.ShapeableImageView;
import android.widget.ImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.ViewGroup;
import android.app.Dialog;
import android.app.AlertDialog;
import android.widget.Button;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.Transaction;
import android.widget.ProgressBar;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.gms.ads.OnUserEarnedRewardListener;
import com.google.android.gms.ads.rewarded.RewardItem;

import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.RequestConfiguration;
import java.util.Arrays;
import android.os.Handler;
import android.os.Looper;
import android.app.ProgressDialog;

public class HomeActivity extends AppCompatActivity implements 
    SettingsDialog.OnHomeClickListener, 
    SettingsDialog.OnRetryClickListener,
    ProfileDialog.OnProfileUpdateListener {
    private static final String TAG = "HomeActivity";
    private static final String REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"; // Test ad unit ID
    private TextView blockText;
    private TextView burstText;
    private View crownIcon;
    private CardView dailyVictoriesCard;
    private CardView leaderboardsButton;
    private CardView classicButton;
    private TextView victoryCountText;
    private TextView coinCountText;
    private ImageButton addCoinsButton;
    private TextView profileNameText;
    private ImageView profileImageView;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private static final int STYLE_PRICE = 5; // Price for each style
    private SharedPreferences gamePrefs;
    private RewardedAd rewardedAd;
    private boolean isLoadingAd = false;
    private static final int REWARD_AMOUNT = 50; // Number of coins to give as reward
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        
        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        
        // Initialize AdMob with a slight delay to ensure proper initialization
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            MobileAds.initialize(this, initStatus -> {
                Log.d(TAG, "AdMob SDK initialized");
                // Configure test device
                RequestConfiguration configuration = new RequestConfiguration.Builder()
                    .setTestDeviceIds(Arrays.asList("A057DE32C5AD3CCD72DA135F46E4B232"))
                    .build();
                MobileAds.setRequestConfiguration(configuration);
                loadRewardedAd(null); // Initial load doesn't need callback
            });
        }, 2000); // 2 second delay
        
        gamePrefs = getSharedPreferences("game_data", MODE_PRIVATE);
        
        // Initialize views
        initializeViews();
        
        // Load user profile
        loadUserProfile();
        
        // Load animations
        android.view.animation.Animation bounceAnim = AnimationUtils.loadAnimation(this, R.anim.bounce);
        android.view.animation.Animation fadeInAnim = AnimationUtils.loadAnimation(this, R.anim.fade_in);
        
        // Apply animations
        blockText.startAnimation(bounceAnim);
        burstText.startAnimation(bounceAnim);
        crownIcon.startAnimation(fadeInAnim);
        dailyVictoriesCard.startAnimation(fadeInAnim);
        leaderboardsButton.startAnimation(fadeInAnim);
        classicButton.startAnimation(fadeInAnim);
        
        // Initialize coin counter
        updateCoinCount();
        addCoinsButton.setOnClickListener(v -> {
            showRewardedAd();
        });
        
        // Set up click listeners
        classicButton.setOnClickListener(v -> {
            // Start classic mode (current main game)
            Intent intent = new Intent(HomeActivity.this, MainActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });
        
        leaderboardsButton.setOnClickListener(v -> {
            Intent intent = new Intent(HomeActivity.this, LeaderboardActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });

        // Initialize shop button
        CardView shopButton = findViewById(R.id.shopButton);
        shopButton.startAnimation(fadeInAnim);
        shopButton.setOnClickListener(v -> {
            Intent intent = new Intent(HomeActivity.this, ShopActivity.class);
            startActivity(intent);
        });
        
        ImageButton settingsButton = findViewById(R.id.settingsButton);
        settingsButton.setOnClickListener(v -> showSettingsDialog());
        
        // Set up profile image click listener
        View profileCard = findViewById(R.id.profileCard);
        ImageView profileImage = profileCard.findViewById(R.id.avatarImage);
        profileImage.setOnClickListener(v -> showProfileDialog());
        
        // Update daily victories count
        updateDailyVictories();
    }

    private void initializeViews() {
        blockText = findViewById(R.id.blockText);
        burstText = findViewById(R.id.burstText);
        crownIcon = findViewById(R.id.crownIcon);
        dailyVictoriesCard = findViewById(R.id.dailyVictoriesCard);
        leaderboardsButton = findViewById(R.id.leaderboardsButton);
        classicButton = findViewById(R.id.classicButton);
        coinCountText = findViewById(R.id.coinCountText);
        addCoinsButton = findViewById(R.id.addCoinsButton);
        victoryCountText = findViewById(R.id.victoryCountText);
        
        // Update profile view IDs to match profile_card.xml
        View profileCard = findViewById(R.id.profileCard);
        if (profileCard == null) {
            Log.e(TAG, "initializeViews: profileCard not found in layout");
            return;
        }
        
        profileNameText = profileCard.findViewById(R.id.profileName);
        if (profileNameText == null) {
            Log.e(TAG, "initializeViews: profileName not found in profileCard");
        }
        
        profileImageView = profileCard.findViewById(R.id.avatarImage);
        if (profileImageView == null) {
            Log.e(TAG, "initializeViews: avatarImage not found in profileCard");
        }

        // Set up Firebase realtime listener for coins
        if (mAuth.getCurrentUser() != null) {
            db.collection("users").document(mAuth.getCurrentUser().getUid())
                .addSnapshotListener((snapshot, e) -> {
                    if (e != null) {
                        Log.w(TAG, "Listen failed.", e);
                        return;
                    }

                    if (snapshot != null && snapshot.exists()) {
                        Long coins = snapshot.getLong("totalCoins");
                        if (coins != null && coinCountText != null) {
                            coinCountText.setText(String.valueOf(coins));
                        }
                    }
                });
        }
    }
    
    private void loadUserProfile() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            Log.e(TAG, "loadUserProfile: No user is signed in");
            Toast.makeText(this, "Please sign in again", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        Log.d(TAG, "loadUserProfile: Loading profile for user: " + user.getUid());
        
        // Set default display name while loading
        if (user.getDisplayName() != null) {
            profileNameText.setText(user.getDisplayName());
        }
        
        db.collection("users").document(user.getUid())
            .get()
            .addOnSuccessListener(document -> {
                if (document != null && document.exists()) {
                    Log.d(TAG, "loadUserProfile: Document exists, validating data...");
                    validateAndUpdateProfile(document);
                } else {
                    Log.w(TAG, "loadUserProfile: No profile document exists");
                    // Create default profile if it doesn't exist
                    createDefaultProfile(user);
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "loadUserProfile: Error loading profile", e);
                Toast.makeText(this, "Failed to load profile. Please try again.", Toast.LENGTH_SHORT).show();
            });
    }

    private void validateAndUpdateProfile(DocumentSnapshot document) {
        try {
            Map<String, Object> updates = new HashMap<>();
            boolean needsUpdate = false;

            // Validate required fields
            if (!document.contains("totalCoins")) {
                Log.d(TAG, "validateAndUpdateProfile: Missing totalCoins, setting default");
                updates.put("totalCoins", 150);
                needsUpdate = true;
            }

            if (!document.contains("ownedStyles")) {
                Log.d(TAG, "validateAndUpdateProfile: Missing ownedStyles, setting default");
                updates.put("ownedStyles", "forest_valley");
                needsUpdate = true;
            }

            if (!document.contains("selectedStyle")) {
                Log.d(TAG, "validateAndUpdateProfile: Missing selectedStyle, setting default");
                updates.put("selectedStyle", "forest_valley");
                needsUpdate = true;
            }

            if (!document.contains("bestScore")) {
                Log.d(TAG, "validateAndUpdateProfile: Missing bestScore, setting default");
                updates.put("bestScore", 0);
                needsUpdate = true;
            }

            if (!document.contains("gamesPlayed")) {
                Log.d(TAG, "validateAndUpdateProfile: Missing gamesPlayed, setting default");
                updates.put("gamesPlayed", 0);
                needsUpdate = true;
            }

            if (!document.contains("soundEnabled")) {
                Log.d(TAG, "validateAndUpdateProfile: Missing soundEnabled, setting default");
                updates.put("soundEnabled", true);
                needsUpdate = true;
            }

            if (!document.contains("bgmEnabled")) {
                Log.d(TAG, "validateAndUpdateProfile: Missing bgmEnabled, setting default");
                updates.put("bgmEnabled", true);
                needsUpdate = true;
            }

            if (!document.contains("selectedAvatar")) {
                Log.d(TAG, "validateAndUpdateProfile: Missing selectedAvatar, setting default");
                updates.put("selectedAvatar", 1);
                needsUpdate = true;
            }

            if (needsUpdate) {
                Log.d(TAG, "validateAndUpdateProfile: Updating profile with missing fields");
                FirebaseUser user = mAuth.getCurrentUser();
                if (user != null) {
                    db.collection("users").document(user.getUid())
                        .update(updates)
                        .addOnSuccessListener(aVoid -> {
                            Log.d(TAG, "validateAndUpdateProfile: Profile updated successfully");
                            loadUserProfile(); // Reload profile after update
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "validateAndUpdateProfile: Error updating profile", e);
                            Toast.makeText(this, "Error updating profile data", Toast.LENGTH_SHORT).show();
                        });
                }
            } else {
                Log.d(TAG, "validateAndUpdateProfile: Profile data is valid, updating UI");
                updateUIWithProfileData(document);
            }
        } catch (Exception e) {
            Log.e(TAG, "validateAndUpdateProfile: Error validating profile", e);
            Toast.makeText(this, "Error validating profile data", Toast.LENGTH_SHORT).show();
        }
    }

    private void createDefaultProfile(FirebaseUser user) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("firstName", user.getDisplayName() != null ? user.getDisplayName() : "Guest");
        profile.put("email", user.getEmail());
        profile.put("dateJoined", new java.util.Date());
        profile.put("totalCoins", 150);
        profile.put("ownedStyles", "forest_valley");
        profile.put("selectedStyle", "forest_valley");
        profile.put("bestScore", 0);
        profile.put("gamesPlayed", 0);
        profile.put("consecutiveWins", 0);
        profile.put("soundEnabled", true);
        profile.put("bgmEnabled", true);
        profile.put("selectedAvatar", 1);

        Log.d(TAG, "createDefaultProfile: Creating new profile for user: " + user.getUid());

        db.collection("users").document(user.getUid())
            .set(profile)
            .addOnSuccessListener(aVoid -> {
                Log.d(TAG, "createDefaultProfile: Default profile created successfully");
                loadUserProfile(); // Reload profile after creation
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "createDefaultProfile: Error creating default profile", e);
                Toast.makeText(this, "Failed to create profile", Toast.LENGTH_SHORT).show();
            });
    }

    private void updateUIWithProfileData(DocumentSnapshot document) {
        try {
            Log.d(TAG, "updateUIWithProfileData: Starting UI update");
            
            // Check if UI elements are properly initialized
            if (profileNameText == null) {
                Log.e(TAG, "updateUIWithProfileData: profileNameText is null");
                return;
            }
            if (profileImageView == null) {
                Log.e(TAG, "updateUIWithProfileData: profileImageView is null");
                return;
            }
            if (coinCountText == null) {
                Log.e(TAG, "updateUIWithProfileData: coinCountText is null");
                return;
            }
            if (victoryCountText == null) {
                Log.e(TAG, "updateUIWithProfileData: victoryCountText is null");
                return;
            }

            // Log document data
            Log.d(TAG, "updateUIWithProfileData: Document data: " + document.getData());
            
            // Display name
            String firstName = document.getString("firstName");
            FirebaseUser user = mAuth.getCurrentUser();
            
            if (firstName != null && !firstName.isEmpty()) {
                Log.d(TAG, "updateUIWithProfileData: Setting firstName: " + firstName);
                profileNameText.setText(firstName);
            } else if (user != null && user.getDisplayName() != null) {
                Log.d(TAG, "updateUIWithProfileData: Using display name: " + user.getDisplayName());
                profileNameText.setText(user.getDisplayName());
            } else {
                Log.d(TAG, "updateUIWithProfileData: Using default name: Guest");
                profileNameText.setText("Guest");
            }
            
            // Update coins
            Long coins = document.getLong("totalCoins");
            if (coins != null) {
                Log.d(TAG, "updateUIWithProfileData: Setting coins: " + coins);
                coinCountText.setText(String.valueOf(coins));
            } else {
                Log.e(TAG, "updateUIWithProfileData: totalCoins is null in document");
            }
            
            // Update consecutive wins
            Long wins = document.getLong("consecutiveWins");
            if (wins != null) {
                Log.d(TAG, "updateUIWithProfileData: Setting wins: " + wins);
                victoryCountText.setText("x" + wins);
            } else {
                Log.e(TAG, "updateUIWithProfileData: consecutiveWins is null in document");
                victoryCountText.setText("x0");
            }

            // Update avatar
            Long selectedAvatar = document.getLong("selectedAvatar");
            if (selectedAvatar != null) {
                Log.d(TAG, "updateUIWithProfileData: Setting avatar: " + selectedAvatar);
                int avatarResId = getAvatarResourceId(selectedAvatar.intValue());
                profileImageView.setImageResource(avatarResId);
            } else {
                Log.e(TAG, "updateUIWithProfileData: selectedAvatar is null in document");
                profileImageView.setImageResource(R.drawable.woman);
            }
            
            Log.d(TAG, "updateUIWithProfileData: Profile updated successfully");
        } catch (Exception e) {
            Log.e(TAG, "updateUIWithProfileData: Error updating UI", e);
            Log.e(TAG, "updateUIWithProfileData: Stack trace: ", e);
            Toast.makeText(this, "Error displaying profile data", Toast.LENGTH_SHORT).show();
        }
    }

    private int getAvatarResourceId(int avatarNumber) {
        switch (avatarNumber) {
            case 1: return R.drawable.woman;
            case 2: return R.drawable.man;
            case 3: return R.drawable.meerkat;
            case 4: return R.drawable.womann;
            case 5: return R.drawable.mann;
            default: return R.drawable.woman;
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        updateDailyVictories();
        updateCoinCount();
        loadUserProfile();
        
        // Preload ad if needed
        if (rewardedAd == null && !isLoadingAd) {
            loadRewardedAd(null);
        }
    }
    
    private void updateDailyVictories() {
        SharedPreferences prefs = getSharedPreferences("game_data", MODE_PRIVATE);
        int consecutiveWins = prefs.getInt("consecutive_wins", 0);
        if (victoryCountText != null) {
            victoryCountText.setText("x" + consecutiveWins);
        }
    }

    private void updateCoinCount() {
        // Only use Firebase for coin management
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            db.collection("users").document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        Long coins = document.getLong("totalCoins");
                        if (coins != null && coinCountText != null) {
                            coinCountText.setText(String.valueOf(coins));
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error getting coins", e);
                });
        }
    }

    private void addCoins(int amount) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            DocumentReference userRef = db.collection("users").document(user.getUid());
            db.runTransaction(transaction -> {
                DocumentSnapshot snapshot = transaction.get(userRef);
                long currentCoins = snapshot.getLong("totalCoins");
                transaction.update(userRef, "totalCoins", currentCoins + amount);
                return null;
            }).addOnSuccessListener(aVoid -> {
                Log.d(TAG, "Coins added successfully");
            }).addOnFailureListener(e -> {
                Log.e(TAG, "Error adding coins", e);
            });
        }
    }

    private void removeCoins(int amount) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            DocumentReference userRef = db.collection("users").document(user.getUid());
            db.runTransaction(transaction -> {
                DocumentSnapshot snapshot = transaction.get(userRef);
                long currentCoins = snapshot.getLong("totalCoins");
                if (currentCoins >= amount) {
                    transaction.update(userRef, "totalCoins", currentCoins - amount);
                }
                return null;
            }).addOnSuccessListener(aVoid -> {
                Log.d(TAG, "Coins removed successfully");
            }).addOnFailureListener(e -> {
                Log.e(TAG, "Error removing coins", e);
            });
        }
    }

    private void setupStyleCard(Dialog dialog, int cardId, String styleName, String styleResource) {
        CardView card = dialog.findViewById(cardId);
        if (card != null) {
            card.setOnClickListener(v -> {
                SharedPreferences prefs = getSharedPreferences("game_data", MODE_PRIVATE);
                int currentCoins = prefs.getInt("coins", 150);
                boolean isStyleOwned = prefs.getBoolean("style_" + styleName, false);
                
                if (isStyleOwned) {
                    // Apply the style if already owned
                    applyBackgroundStyle(styleName, styleResource);
                    dialog.dismiss();
                } else if (currentCoins >= STYLE_PRICE) {
                    // Show purchase confirmation
                    new AlertDialog.Builder(this)
                        .setTitle("Purchase Style")
                        .setMessage("Would you like to purchase " + styleName.replace("_", " ") + " style for " + STYLE_PRICE + " coins?")
                        .setPositiveButton("Purchase", (dialogInterface, i) -> {
                            // Deduct coins
                            removeCoins(STYLE_PRICE);
                            
                            // Save purchase
                            prefs.edit().putBoolean("style_" + styleName, true).apply();
                            
                            // Apply the style
                            applyBackgroundStyle(styleName, styleResource);
                            
                            Toast.makeText(this, "Style purchased successfully!", Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                } else {
                    Toast.makeText(this, "Not enough coins! You need " + STYLE_PRICE + " coins.", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void applyBackgroundStyle(String styleName, String styleResource) {
        // Save the selected style
        gamePrefs.edit().putString("selected_style", styleName).apply();
        
        // Update the game background
        Intent intent = new Intent("com.example.blockburst.STYLE_CHANGED");
        intent.putExtra("style_resource", styleResource);
        sendBroadcast(intent);
        
        Toast.makeText(this, "Style applied!", Toast.LENGTH_SHORT).show();
    }

    private void showSettingsDialog() {
        SettingsDialog dialog = new SettingsDialog(this, this, this, this);
        dialog.show();
    }

    private void showProfileDialog() {
        ProfileDialog dialog = new ProfileDialog(this, this);
        dialog.show();
    }

    @Override
    public void onHomeClick() {
        // Already in home, do nothing or refresh
    }

    @Override
    public void onRetryClick() {
        // Implementation for retry in home context
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    public void onProfileUpdated(int avatarResId, String username) {
        // Update profile information
        updateProfileInfo(avatarResId, username);
    }

    private void updateProfileInfo(int avatarResId, String username) {
        // Update the profile image
        if (profileImageView != null) {
            profileImageView.setImageResource(avatarResId);
        }

        // Update the profile name
        if (profileNameText != null) {
            profileNameText.setText(username);
        }

        // Update Firebase if user is logged in
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            db.collection("users").document(user.getUid())
                .update("firstName", username)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Profile updated successfully");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating profile", e);
                    Toast.makeText(this, "Failed to update profile", Toast.LENGTH_SHORT).show();
                });
        }
    }

    private void showRewardedAd() {
        if (rewardedAd == null) {
            if (isLoadingAd) {
                Toast.makeText(this, "Ad is still loading, please wait...", Toast.LENGTH_SHORT).show();
                return;
            }
            
            Log.d(TAG, "The rewarded ad isn't ready yet.");
            Toast.makeText(this, "Loading ad, please wait...", Toast.LENGTH_SHORT).show();
            
            // Show loading indicator
            ProgressDialog progressDialog = new ProgressDialog(this);
            progressDialog.setMessage("Loading ad...");
            progressDialog.setCancelable(true);
            progressDialog.setOnCancelListener(dialog -> {
                isLoadingAd = false; // Reset loading state if user cancels
            });
            progressDialog.show();
            
            // Add timeout to prevent infinite loading
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (isLoadingAd) {
                    isLoadingAd = false;
                    if (progressDialog.isShowing()) {
                        progressDialog.dismiss();
                        Toast.makeText(HomeActivity.this, 
                            "Ad loading timed out. Please try again.", 
                            Toast.LENGTH_SHORT).show();
                    }
                }
            }, 30000); // 30 second timeout
            
            // Load the ad with a callback to show it once loaded
            loadRewardedAd(new OnAdLoadedCallback() {
                @Override
                public void onAdLoaded() {
                    if (progressDialog.isShowing()) {
                        progressDialog.dismiss();
                        if (rewardedAd != null) {
                            showLoadedAd();
                        }
                    }
                }
                
                @Override
                public void onAdFailedToLoad() {
                    if (progressDialog.isShowing()) {
                        progressDialog.dismiss();
                        Toast.makeText(HomeActivity.this, 
                            "Failed to load ad. Please check your internet connection and try again.", 
                            Toast.LENGTH_SHORT).show();
                    }
                }
            });
            return;
        }
        
        showLoadedAd();
    }
    
    private void showLoadedAd() {
        if (rewardedAd == null) {
            return;
        }
        
        rewardedAd.show(this, new OnUserEarnedRewardListener() {
            @Override
            public void onUserEarnedReward(RewardItem rewardItem) {
                addCoins(REWARD_AMOUNT);
                Toast.makeText(HomeActivity.this, 
                    "You earned " + REWARD_AMOUNT + " coins!", 
                    Toast.LENGTH_SHORT).show();
            }
        });

        rewardedAd.setFullScreenContentCallback(
            new FullScreenContentCallback() {
                @Override
                public void onAdShowedFullScreenContent() {
                    Log.d(TAG, "Ad showed fullscreen content.");
                }

                @Override
                public void onAdFailedToShowFullScreenContent(AdError adError) {
                    Log.e(TAG, "Ad failed to show fullscreen content: " + adError.getMessage());
                    rewardedAd = null;
                    loadRewardedAd(null); // Start loading the next ad
                }

                @Override
                public void onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Ad dismissed fullscreen content.");
                    rewardedAd = null;
                    loadRewardedAd(null); // Start loading the next ad
                }
            });
    }
    
    // Callback interface for ad loading
    private interface OnAdLoadedCallback {
        void onAdLoaded();
        void onAdFailedToLoad();
    }
    
    private void loadRewardedAd(OnAdLoadedCallback callback) {
        if (isLoadingAd) {
            Log.d(TAG, "Ad loading already in progress");
            return;
        }
        isLoadingAd = true;

        AdRequest adRequest = new AdRequest.Builder()
            .build();
        Log.d(TAG, "Starting to load rewarded ad with ID: " + REWARDED_AD_UNIT_ID);
        
        try {
            RewardedAd.load(this, REWARDED_AD_UNIT_ID, adRequest,
                new RewardedAdLoadCallback() {
                    @Override
                    public void onAdFailedToLoad(LoadAdError loadAdError) {
                        Log.e(TAG, "Ad failed to load:");
                        Log.e(TAG, "Error code: " + loadAdError.getCode());
                        Log.e(TAG, "Error domain: " + loadAdError.getDomain());
                        Log.e(TAG, "Error message: " + loadAdError.getMessage());
                        rewardedAd = null;
                        isLoadingAd = false;
                        
                        if (callback != null) {
                            callback.onAdFailedToLoad();
                        }
                    }

                    @Override
                    public void onAdLoaded(RewardedAd ad) {
                        Log.d(TAG, "Ad loaded successfully!");
                        rewardedAd = ad;
                        isLoadingAd = false;
                        setupRewardedAdCallbacks();
                        
                        if (callback != null) {
                            callback.onAdLoaded();
                        }
                    }
                });
        } catch (Exception e) {
            Log.e(TAG, "Exception while loading ad: " + e.getMessage());
            isLoadingAd = false;
            if (callback != null) {
                callback.onAdFailedToLoad();
            }
        }
    }

    private void setupRewardedAdCallbacks() {
        if (rewardedAd == null) {
            Log.e(TAG, "setupRewardedAdCallbacks: Rewarded ad is null");
            return;
        }

        rewardedAd.setFullScreenContentCallback(
            new FullScreenContentCallback() {
                @Override
                public void onAdShowedFullScreenContent() {
                    Log.d(TAG, "Ad showed fullscreen content.");
                }

                @Override
                public void onAdFailedToShowFullScreenContent(AdError adError) {
                    Log.e(TAG, "Ad failed to show fullscreen content: " + adError.getMessage());
                    rewardedAd = null;
                    // Load next ad without callback since this is background preloading
                    loadRewardedAd(null);
                }

                @Override
                public void onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Ad dismissed fullscreen content.");
                    rewardedAd = null;
                    // Load next ad without callback since this is background preloading
                    loadRewardedAd(null);
                }
            });
    }
} 