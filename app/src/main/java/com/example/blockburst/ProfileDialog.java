package com.example.blockburst;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.cardview.widget.CardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import android.widget.GridLayout;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import java.util.HashMap;
import java.util.Map;
import android.text.InputType;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.FieldValue;
import android.os.Handler;

public class ProfileDialog extends Dialog {
    private final Context context;
    private TextView usernameText;
    private TextView emailText;
    private TextView highestScoreValue;
    private TextView gamesPlayedValue;
    private ImageView profileImage;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private Button saveButton;
    private Button closeButton;
    private boolean hasNameChanges = false;
    private boolean hasAvatarChanges = false;
    private int pendingAvatarNumber = -1;  // Track avatar number instead of resource ID
    private String pendingUsername = null;
    private OnProfileUpdateListener profileUpdateListener;
    private DocumentReference userRef;

    public interface OnProfileUpdateListener {
        void onProfileUpdated(int avatarResId, String username);
    }

    public ProfileDialog(Context context, OnProfileUpdateListener listener) {
        super(context);
        this.context = context;
        this.profileUpdateListener = listener;
        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() != null) {
            userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_profile);

        // Initialize views
        usernameText = findViewById(R.id.usernameText);
        emailText = findViewById(R.id.emailText);
        highestScoreValue = findViewById(R.id.highestScoreValue);
        gamesPlayedValue = findViewById(R.id.gamesPlayedValue);
        profileImage = findViewById(R.id.profileImage);
        ImageButton editUsernameButton = findViewById(R.id.editUsernameButton);
        ImageButton editAvatarButton = findViewById(R.id.editAvatarButton);
        saveButton = findViewById(R.id.saveButton);
        closeButton = findViewById(R.id.closeButton);

        // Load user data
        loadUserData();

        // Set up click listeners
        editUsernameButton.setOnClickListener(v -> {
            showEditUsernameDialog();
        });
        editAvatarButton.setOnClickListener(v -> showAvatarSelectionDialog());
        saveButton.setOnClickListener(v -> saveChanges());
        closeButton.setOnClickListener(v -> {
            if (hasNameChanges || hasAvatarChanges) {
                showUnsavedChangesDialog();
            } else {
                dismiss();
            }
        });

        updateSaveButtonState();
    }

    private void loadUserData() {
        if (userRef != null) {
            // Get email from Firebase Auth
            FirebaseUser currentUser = mAuth.getCurrentUser();
            String userEmail = currentUser != null ? currentUser.getEmail() : "No email available";
            emailText.setText(userEmail);

            userRef.get().addOnSuccessListener(document -> {
                if (document.exists()) {
                    try {
                        // Load username (using firstName field)
                        String username = document.getString("firstName");
                        if (username != null && !username.isEmpty()) {
                            usernameText.setText(username);
                        } else {
                            // If username is somehow null/empty, use email or default
                            String defaultName = currentUser != null && currentUser.getDisplayName() != null ? 
                                currentUser.getDisplayName() : "Guest";
                            usernameText.setText(defaultName);
                            // Update the missing username in Firestore
                            userRef.update("firstName", defaultName);
                        }

                        // Load games played with validation
                        Long gamesPlayed = document.getLong("gamesPlayed");
                        if (gamesPlayed != null) {
                            gamesPlayedValue.setText(String.valueOf(gamesPlayed));
                        } else {
                            // If gamesPlayed is missing, initialize it
                            gamesPlayedValue.setText("0");
                            userRef.update("gamesPlayed", 0);
                        }

                        // Load best score with validation
                        Long bestScore = document.getLong("bestScore");
                        if (bestScore != null) {
                            highestScoreValue.setText(String.valueOf(bestScore));
                        } else {
                            // If bestScore is missing, initialize it
                            highestScoreValue.setText("0");
                            userRef.update("bestScore", 0);
                        }

                        // Load selected avatar with validation
                        Long selectedAvatar = document.getLong("selectedAvatar");
                        if (selectedAvatar != null) {
                            int avatarResId = getAvatarResourceId(selectedAvatar.intValue());
                            profileImage.setImageResource(avatarResId);
                        } else {
                            // If avatar is missing, set and save default
                            profileImage.setImageResource(R.drawable.woman);
                            userRef.update("selectedAvatar", 1);
                        }
                    } catch (Exception e) {
                        Toast.makeText(context, "Error loading profile data", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    // Document doesn't exist - create new profile with default values
                    Map<String, Object> defaultProfile = new HashMap<>();
                    defaultProfile.put("firstName", currentUser != null && currentUser.getDisplayName() != null ? 
                        currentUser.getDisplayName() : "Guest");
                    defaultProfile.put("gamesPlayed", 0);
                    defaultProfile.put("bestScore", 0);
                    defaultProfile.put("selectedAvatar", 1);
                    defaultProfile.put("totalCoins", 150);
                    defaultProfile.put("ownedStyles", "forest_valley");
                    defaultProfile.put("selectedStyle", "forest_valley");
                    defaultProfile.put("soundEnabled", true);
                    defaultProfile.put("bgmEnabled", true);

                    userRef.set(defaultProfile)
                        .addOnSuccessListener(aVoid -> {
                            Toast.makeText(context, "New profile created", Toast.LENGTH_SHORT).show();
                            loadUserData(); // Reload after creating profile
                        })
                        .addOnFailureListener(e -> {
                            Toast.makeText(context, "Failed to create profile", Toast.LENGTH_SHORT).show();
                        });
                }
            }).addOnFailureListener(e -> {
                Toast.makeText(context, "Failed to load profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
        } else {
            // Handle not logged in state
            usernameText.setText("Guest");
            emailText.setText("Not logged in");
            highestScoreValue.setText("0");
            gamesPlayedValue.setText("0");
            profileImage.setImageResource(R.drawable.woman);
        }
    }

    private int getAvatarResourceId(int avatarNumber) {
        switch (avatarNumber) {
            // Person with long dark hair in green top
            case 1: return R.drawable.woman;
            // Person with short brown hair in blue suit
            case 2: return R.drawable.man;
            // Orange fox/meerkat character
            case 3: return R.drawable.meerkat;
            // Person with dark hair in red hoodie
            case 4: return R.drawable.womann;
            // Person with dark hair in green/blue outfit
            case 5: return R.drawable.mann;
            default: return R.drawable.woman;
        }
    }

    private void showEditUsernameDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("Edit Username");

        final EditText input = new EditText(context);
        input.setText(usernameText.getText());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(input);

        builder.setPositiveButton("OK", (dialog, which) -> {
            String newUsername = input.getText().toString().trim();
            if (!newUsername.isEmpty()) {
                pendingUsername = newUsername;
                usernameText.setText(newUsername);
                hasNameChanges = true;
                updateSaveButtonState();
            }
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void saveChanges() {
        if (userRef != null) {
            // First get the current user data
            userRef.get().addOnSuccessListener(document -> {
                Map<String, Object> updates = new HashMap<>();
                
                if (!document.exists()) {
                    // Create new document with required initial values
                    updates.put("totalCoins", 150);
                    updates.put("ownedStyles", "forest_valley");
                    updates.put("selectedStyle", "forest_valley");
                    updates.put("bestScore", 0);
                    updates.put("gamesPlayed", 0);
                    updates.put("soundEnabled", true);
                    updates.put("bgmEnabled", true);
                    updates.put("firstName", pendingUsername != null ? pendingUsername : "Guest");
                    updates.put("selectedAvatar", pendingAvatarNumber != -1 ? pendingAvatarNumber : 1);
                    
                    userRef.set(updates)
                        .addOnSuccessListener(aVoid -> handleSuccessfulUpdate())
                        .addOnFailureListener(e -> handleFailedUpdate(e));
                } else {
                    // Always include both username and avatar in updates
                    String updatedUsername = hasNameChanges && pendingUsername != null ? 
                        pendingUsername : document.getString("firstName");
                    Long avatarValue = document.getLong("selectedAvatar");
                    int updatedAvatar = hasAvatarChanges && pendingAvatarNumber != -1 ? 
                        pendingAvatarNumber : (avatarValue != null ? avatarValue.intValue() : 1);
                    
                    updates.put("firstName", updatedUsername);
                    updates.put("selectedAvatar", updatedAvatar);

                    // Only update if there are actual changes
                    if (hasNameChanges || hasAvatarChanges) {
                        userRef.update(updates)
                            .addOnSuccessListener(aVoid -> handleSuccessfulUpdate())
                            .addOnFailureListener(e -> handleFailedUpdate(e));
                    } else {
                        dismiss();
                    }
                }
            }).addOnFailureListener(e -> {
                Toast.makeText(context, "Failed to load profile data: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
        } else {
            dismiss();
        }
    }

    private void handleSuccessfulUpdate() {
        hasNameChanges = false;
        hasAvatarChanges = false;
        
        // Update the UI in HomeActivity
        if (profileUpdateListener != null) {
            int currentAvatarResId = pendingAvatarNumber != -1 ? 
                getAvatarResourceId(pendingAvatarNumber) : 
                getAvatarResourceId(getCurrentAvatarNumber());
                
            String currentUsername = pendingUsername != null ? 
                pendingUsername : 
                usernameText.getText().toString();
                
            profileUpdateListener.onProfileUpdated(currentAvatarResId, currentUsername);
        }
        
        pendingUsername = null;
        pendingAvatarNumber = -1;
        updateSaveButtonState();
        Toast.makeText(context, "Profile updated successfully", Toast.LENGTH_SHORT).show();
        dismiss();
    }

    private void handleFailedUpdate(Exception e) {
        String errorMessage = e.getMessage();
        if (errorMessage != null) {
            Toast.makeText(context, "Failed to update profile: " + errorMessage, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(context, "Failed to update profile", Toast.LENGTH_LONG).show();
        }
    }

    private void showAvatarSelectionDialog() {
        Dialog avatarDialog = new Dialog(context);
        avatarDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        avatarDialog.setContentView(R.layout.dialog_avatar_selection);

        GridLayout avatarGrid = avatarDialog.findViewById(R.id.avatarGrid);
        Button cancelButton = avatarDialog.findViewById(R.id.cancelButton);
        
        int[] avatarResources = {
            R.drawable.woman,
            R.drawable.man,
            R.drawable.meerkat,
            R.drawable.womann,
            R.drawable.mann
        };

        for (int i = 0; i < avatarResources.length; i++) {
            ImageView avatarView = new ImageView(context);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 200;
            params.height = 200;
            params.setMargins(16, 16, 16, 16);
            avatarView.setLayoutParams(params);
            avatarView.setImageResource(avatarResources[i]);
            avatarView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            
            final int avatarNumber = i + 1;
            avatarView.setOnClickListener(v -> {
                profileImage.setImageResource(avatarResources[avatarNumber - 1]);
                pendingAvatarNumber = avatarNumber;
                hasAvatarChanges = true;
                updateSaveButtonState();
                avatarDialog.dismiss();
            });
            
            avatarGrid.addView(avatarView);
        }

        // Set up cancel button
        if (cancelButton != null) {
            cancelButton.setOnClickListener(v -> avatarDialog.dismiss());
        }

        avatarDialog.show();
    }

    private int getCurrentAvatarNumber() {
        // Get the current avatar number based on the displayed image
        Drawable currentDrawable = profileImage.getDrawable();
        if (currentDrawable != null) {
            if (currentDrawable instanceof BitmapDrawable) {
                Bitmap currentBitmap = ((BitmapDrawable) currentDrawable).getBitmap();
                // Compare with resource bitmaps to find the match
                int[] avatarResources = {
                    R.drawable.woman,
                    R.drawable.man,
                    R.drawable.meerkat,
                    R.drawable.womann,
                    R.drawable.mann
                };
                
                for (int i = 0; i < avatarResources.length; i++) {
                    Bitmap resourceBitmap = BitmapFactory.decodeResource(context.getResources(), avatarResources[i]);
                    if (resourceBitmap != null && currentBitmap.sameAs(resourceBitmap)) {
                        return i + 1;
                    }
                }
            }
        }
        return 1; // Default to first avatar if no match found
    }

    private int getCurrentAvatarResourceId() {
        return getAvatarResourceId(getCurrentAvatarNumber());
    }

    private void showUnsavedChangesDialog() {
        new AlertDialog.Builder(context)
            .setTitle("Unsaved Changes")
            .setMessage("You have unsaved changes. Do you want to save them before closing?")
            .setPositiveButton("Save", (dialog, which) -> {
                saveChanges();
                dismiss();
            })
            .setNegativeButton("Discard", (dialog, which) -> dismiss())
            .setNeutralButton("Cancel", null)
            .show();
    }

    private void updateSaveButtonState() {
        boolean hasChanges = hasNameChanges || hasAvatarChanges;
        saveButton.setEnabled(hasChanges);
        saveButton.setAlpha(hasChanges ? 1.0f : 0.5f);
    }

    @Override
    public void dismiss() {
        if (hasNameChanges || hasAvatarChanges) {
            showUnsavedChangesDialog();
        } else {
            super.dismiss();
        }
    }
} 