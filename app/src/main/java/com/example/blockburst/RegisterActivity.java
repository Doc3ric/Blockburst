package com.example.blockburst;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;
import android.view.View;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.SignInButton;
import com.google.android.gms.common.api.ApiException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.GoogleAuthProvider;
import android.app.Dialog;
import java.util.ArrayList;

public class RegisterActivity extends AppCompatActivity {
    private EditText firstNameEditText, lastNameEditText, emailEditText, passwordEditText;
    private Button createAccountButton;
    private TextView loginLink;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private static final int RC_SIGN_IN = 9002;
    private GoogleSignInClient mGoogleSignInClient;
    private SignInButton googleSignInButton;
    private Dialog loadingDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        firstNameEditText = findViewById(R.id.firstNameEditText);
        lastNameEditText = findViewById(R.id.lastNameEditText);
        emailEditText = findViewById(R.id.emailEditText);
        passwordEditText = findViewById(R.id.passwordEditText);
        createAccountButton = findViewById(R.id.createAccountButton);
        loginLink = findViewById(R.id.loginLink);
        googleSignInButton = findViewById(R.id.googleSignInButton);

        createAccountButton.setOnClickListener(v -> registerUser());
        loginLink.setOnClickListener(v -> {
            startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
            finish();
        });

        // Configure Google Sign In
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .requestProfile()
                .build();
        mGoogleSignInClient = GoogleSignIn.getClient(this, gso);
        googleSignInButton.setOnClickListener(v -> signInWithGoogle());
    }

    private void showLoadingDialog() {
        if (loadingDialog == null) {
            loadingDialog = new Dialog(this);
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

    private void registerUser() {
        showLoadingDialog();
        String firstName = firstNameEditText.getText().toString().trim();
        String lastName = lastNameEditText.getText().toString().trim();
        String email = emailEditText.getText().toString().trim();
        String password = passwordEditText.getText().toString().trim();

        if (TextUtils.isEmpty(firstName) || TextUtils.isEmpty(lastName) || TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, "Please fill in all fields.", Toast.LENGTH_SHORT).show();
            hideLoadingDialog();
            return;
        }
        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters.", Toast.LENGTH_SHORT).show();
            hideLoadingDialog();
            return;
        }

        mAuth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    FirebaseUser user = mAuth.getCurrentUser();
                    if (user != null) {
                        // Create user profile in Firestore
                        Map<String, Object> profile = new HashMap<>();
                        profile.put("firstName", firstName);
                        profile.put("lastName", lastName);
                        profile.put("email", email);
                        profile.put("dateJoined", new java.util.Date());
                        profile.put("gamesPlayed", 0);
                        profile.put("bestScore", 0);
                        profile.put("consecutiveWins", 0);
                        profile.put("totalCoins", 150);
                        profile.put("level", 1);
                        profile.put("achievements", new ArrayList<String>());
                        profile.put("selectedAvatar", 1); // Default avatar

                        db.collection("users").document(user.getUid())
                            .set(profile)
                            .addOnSuccessListener(aVoid -> {
                                hideLoadingDialog();
                                // Send email verification
                                user.sendEmailVerification().addOnCompleteListener(verifyTask -> {
                                    if (verifyTask.isSuccessful()) {
                                        View dialogView = getLayoutInflater().inflate(R.layout.dialog_verify_email, null);
                                        TextView dialogMessage = dialogView.findViewById(R.id.dialogMessage);
                                        dialogMessage.setText("A verification email has been sent to " + email + ". Please verify your email before logging in.");

                                        AlertDialog dialog = new AlertDialog.Builder(RegisterActivity.this)
                                            .setView(dialogView)
                                            .setCancelable(false)
                                            .create();

                                        Button okButton = dialogView.findViewById(R.id.dialogOkButton);
                                        okButton.setOnClickListener(v -> {
                                            dialog.dismiss();
                                            mAuth.signOut();
                                            startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
                                            finish();
                                        });

                                        dialog.show();
                                    } else {
                                        Toast.makeText(RegisterActivity.this, "Failed to send verification email.", Toast.LENGTH_SHORT).show();
                                    }
                                });
                            })
                            .addOnFailureListener(e -> {
                                hideLoadingDialog();
                                Toast.makeText(RegisterActivity.this, "Failed to create profile.", Toast.LENGTH_SHORT).show();
                            });
                    }
                } else {
                    hideLoadingDialog();
                    Toast.makeText(RegisterActivity.this, "Registration failed: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
    }

    private void signInWithGoogle() {
        showLoadingDialog();
        Intent signInIntent = mGoogleSignInClient.getSignInIntent();
        startActivityForResult(signInIntent, RC_SIGN_IN);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == RC_SIGN_IN) {
            Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
            try {
                GoogleSignInAccount account = task.getResult(ApiException.class);
                firebaseAuthWithGoogle(account.getIdToken());
            } catch (ApiException e) {
                hideLoadingDialog();
                Toast.makeText(this, "Google sign in failed.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void firebaseAuthWithGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(this, new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(@NonNull Task<AuthResult> task) {
                        hideLoadingDialog();
                        if (task.isSuccessful()) {
                            // Save user profile to Firestore if new user
                            FirebaseUser user = mAuth.getCurrentUser();
                            if (user != null) {
                                // Get the Google Sign In account to ensure we have the latest photo url
                                GoogleSignInAccount acct = GoogleSignIn.getLastSignedInAccount(RegisterActivity.this);
                                
                                Map<String, Object> profile = new HashMap<>();
                                profile.put("firstName", user.getDisplayName() != null ? user.getDisplayName().split(" ")[0] : "");
                                profile.put("lastName", user.getDisplayName() != null ? user.getDisplayName().split(" ")[1] : "");
                                profile.put("email", user.getEmail());
                                profile.put("dateJoined", new java.util.Date());
                                profile.put("gamesPlayed", 0);
                                profile.put("bestScore", 0);
                                profile.put("consecutiveWins", 0);
                                profile.put("totalCoins", 150);
                                profile.put("level", 1);
                                profile.put("achievements", new ArrayList<String>());
                                
                                // Try to get photo URL from multiple sources
                                String photoUrl = null;
                                if (acct != null && acct.getPhotoUrl() != null) {
                                    photoUrl = acct.getPhotoUrl().toString();
                                } else if (user.getPhotoUrl() != null) {
                                    photoUrl = user.getPhotoUrl().toString();
                                }
                                
                                if (photoUrl != null) {
                                    // Ensure we get the highest resolution image
                                    if (!photoUrl.contains("s96-c")) {
                                        photoUrl = photoUrl.replace("s96-c", "s400-c");
                                    }
                                    profile.put("profilePictureUrl", photoUrl);
                                }
                                
                                // Update the profile in Firestore
                                db.collection("users").document(user.getUid())
                                    .set(profile)
                                    .addOnSuccessListener(aVoid -> {
                                        startActivity(new Intent(RegisterActivity.this, HomeActivity.class));
                                        finish();
                                    })
                                    .addOnFailureListener(e -> {
                                        Toast.makeText(RegisterActivity.this, "Failed to save profile.", Toast.LENGTH_SHORT).show();
                                    });
                            }
                        } else {
                            Toast.makeText(RegisterActivity.this, "Google authentication failed.", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }
} 