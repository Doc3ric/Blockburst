package com.example.blockburst;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.FirebaseFirestoreException;

public class ShopActivity extends AppCompatActivity {
    private int currentCoins;
    private String selectedStyle;
    private TextView coinBalanceText;
    private ListenerRegistration coinsListener;
    private ListenerRegistration styleListener;

    // Firebase
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private DocumentReference userRef;

    // Style cards
    private CardView forestValleyCard;
    private CardView candyLandCard;
    private CardView spaceAdventureCard;
    private CardView desertTownCard;
    private CardView enchantedForestCard;
    private CardView lakeParadiseCard;

    // Style prices - all set to 5 coins
    private static final int FOREST_VALLEY_PRICE = 5;
    private static final int CANDY_LAND_PRICE = 5;
    private static final int SPACE_ADVENTURE_PRICE = 5;
    private static final int DESERT_TOWN_PRICE = 5;
    private static final int ENCHANTED_FOREST_PRICE = 5;
    private static final int LAKE_PARADISE_PRICE = 5;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shop);

        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
            setupCoinsListener();
            setupStyleListener();
        }

        // Initialize views
        initializeViews();
        setupBackButton();
        updateAllCards();
    }

    private void setupStyleListener() {
        styleListener = userRef.addSnapshotListener((snapshot, e) -> {
            if (e != null) {
                Toast.makeText(this, "Error loading styles", Toast.LENGTH_SHORT).show();
                return;
            }

            if (snapshot != null && snapshot.exists()) {
                selectedStyle = snapshot.getString("selectedStyle");
                if (selectedStyle == null) {
                    selectedStyle = "forest_valley"; // Default style
                    userRef.update("selectedStyle", selectedStyle);
                }
                updateAllCards();
            }
        });
    }

    private void setupCoinsListener() {
        coinsListener = userRef.addSnapshotListener((snapshot, e) -> {
            if (e != null) {
                Toast.makeText(this, "Error loading coins", Toast.LENGTH_SHORT).show();
                return;
            }

            if (snapshot != null && snapshot.exists()) {
                currentCoins = snapshot.getLong("totalCoins").intValue();
                // Update coin display with animation
                if (coinBalanceText != null) {
                    // Create fade out animation
                    coinBalanceText.animate()
                        .alpha(0f)
                        .setDuration(150)
                        .withEndAction(() -> {
                            // Update text
                            coinBalanceText.setText(String.valueOf(currentCoins));
                            // Create fade in animation
                            coinBalanceText.animate()
                                .alpha(1f)
                                .setDuration(150)
                                .start();
                        }).start();
                }
                updateAllCards();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (coinsListener != null) {
            coinsListener.remove();
        }
        if (styleListener != null) {
            styleListener.remove();
        }
    }

    private void initializeViews() {
        // Initialize coin balance
        coinBalanceText = findViewById(R.id.coinBalanceText);
        
        // Initialize cards
        forestValleyCard = findViewById(R.id.forestValleyCard);
        candyLandCard = findViewById(R.id.candyLandCard);
        spaceAdventureCard = findViewById(R.id.spaceAdventureCard);
        desertTownCard = findViewById(R.id.desertTownCard);
        enchantedForestCard = findViewById(R.id.enchantedForestCard);
        lakeParadiseCard = findViewById(R.id.lakeParadiseCard);

        // Set up click listeners
        setupCardClickListener(forestValleyCard, "forest_valley", FOREST_VALLEY_PRICE);
        setupCardClickListener(candyLandCard, "candy_land", CANDY_LAND_PRICE);
        setupCardClickListener(spaceAdventureCard, "space_adventure", SPACE_ADVENTURE_PRICE);
        setupCardClickListener(desertTownCard, "desert_town", DESERT_TOWN_PRICE);
        setupCardClickListener(enchantedForestCard, "enchanted_forest", ENCHANTED_FOREST_PRICE);
        setupCardClickListener(lakeParadiseCard, "lake_paradise", LAKE_PARADISE_PRICE);
    }

    private void updateCoinBalance() {
        if (coinBalanceText != null) {
            coinBalanceText.setText(String.valueOf(currentCoins));
        }
    }

    private boolean purchaseStyle(String styleName, int price) {
        if (currentCoins >= price) {
            // Create a transaction to ensure atomic update
            db.runTransaction(transaction -> {
                DocumentSnapshot snapshot = transaction.get(userRef);
                long currentCoins = snapshot.getLong("totalCoins");
                String currentOwnedStyles = snapshot.getString("ownedStyles");
                
                if (currentCoins < price) {
                    throw new FirebaseFirestoreException("Not enough coins", 
                        FirebaseFirestoreException.Code.ABORTED);
                }
                
                // Add the new style to owned styles
                String newOwnedStyles = currentOwnedStyles == null || currentOwnedStyles.isEmpty() 
                    ? styleName 
                    : currentOwnedStyles + "," + styleName;
                
                // Update the document
                transaction.update(userRef, 
                    "totalCoins", currentCoins - price,
                    "ownedStyles", newOwnedStyles,
                    "selectedStyle", styleName  // Set the newly purchased style as selected
                );
                
                return null;
            }).addOnSuccessListener(aVoid -> {
                Toast.makeText(this, "Style purchased and selected!", Toast.LENGTH_SHORT).show();
                selectedStyle = styleName;  // Update local state
                updateAllCards();
            }).addOnFailureListener(e -> {
                Toast.makeText(this, "Purchase failed! Please try again.", Toast.LENGTH_SHORT).show();
            });
            return true;
        }
        return false;
    }

    private void setupBackButton() {
        ImageButton backButton = findViewById(R.id.backButton);
        backButton.setOnClickListener(v -> finish());
    }

    private void setupCardClickListener(CardView card, String styleName, int price) {
        Button actionButton = card.findViewById(getActionButtonId(styleName));
        TextView ownedStatus = card.findViewById(getOwnedStatusId(styleName));
        ImageView selectedIcon = card.findViewById(getSelectedIconId(styleName));
        View priceContainer = card.findViewById(getPriceContainerId(styleName));

        checkStyleOwnership(styleName, owned -> {
            if (owned) {
                actionButton.setText("Select");
                actionButton.setEnabled(!styleName.equals(selectedStyle));
                actionButton.setAlpha(styleName.equals(selectedStyle) ? 0.5f : 1.0f);
                ownedStatus.setVisibility(View.VISIBLE);
                selectedIcon.setVisibility(selectedStyle != null && selectedStyle.equals(styleName) ? View.VISIBLE : View.GONE);
                priceContainer.setVisibility(View.GONE);

                // Add checkmark icon next to "Owned" status
                ownedStatus.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_check_small, 0, 0, 0);
                ownedStatus.setCompoundDrawablePadding(8);

                actionButton.setOnClickListener(v -> {
                    if (!styleName.equals(selectedStyle)) {
                        userRef.update("selectedStyle", styleName)
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, getStyleDisplayName(styleName) + " selected!", Toast.LENGTH_SHORT).show();
                                selectedStyle = styleName;
                                updateAllCards();
                            })
                            .addOnFailureListener(e -> Toast.makeText(this, "Failed to select style", Toast.LENGTH_SHORT).show());
                    }
                });
            } else {
                actionButton.setText("Buy");
                boolean canAfford = currentCoins >= price;
                actionButton.setEnabled(canAfford);
                actionButton.setAlpha(canAfford ? 1.0f : 0.5f);
                ownedStatus.setVisibility(View.GONE);
                selectedIcon.setVisibility(View.GONE);
                priceContainer.setVisibility(View.VISIBLE);

                // Show insufficient funds message if can't afford
                TextView priceText = card.findViewById(getPriceTextId(styleName));
                if (!canAfford) {
                    priceText.setTextColor(getResources().getColor(android.R.color.holo_red_light));
                    TextView insufficientFunds = card.findViewById(getInsufficientFundsId(styleName));
                    if (insufficientFunds != null) {
                        insufficientFunds.setVisibility(View.VISIBLE);
                    }
                }

                actionButton.setOnClickListener(v -> {
                    if (currentCoins >= price) {
                        showPurchaseConfirmationDialog(styleName, price);
                    } else {
                        Toast.makeText(this, "Not enough coins!", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void showPurchaseConfirmationDialog(String styleName, int price) {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_purchase_confirmation);
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);

        TextView titleText = dialog.findViewById(R.id.dialogTitle);
        TextView messageText = dialog.findViewById(R.id.dialogMessage);
        Button confirmButton = dialog.findViewById(R.id.confirmButton);
        Button cancelButton = dialog.findViewById(R.id.cancelButton);
        ImageView stylePreview = dialog.findViewById(R.id.stylePreview);

        titleText.setText("Purchase " + getStyleDisplayName(styleName) + "?");
        messageText.setText("This will cost " + price + " coins");
        stylePreview.setImageResource(getStyleResource(styleName));

        confirmButton.setOnClickListener(v -> {
            if (purchaseStyle(styleName, price)) {
                dialog.dismiss();
            }
        });

        cancelButton.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void checkStyleOwnership(String styleName, OnStyleOwnershipChecked callback) {
        if (styleName.equals("forest_valley")) {
            callback.onResult(true); // Default style is always owned
            return;
        }
        
        userRef.get().addOnSuccessListener(document -> {
            if (document.exists()) {
                String ownedStyles = document.getString("ownedStyles");
                boolean isOwned = ownedStyles != null && ownedStyles.contains(styleName);
                callback.onResult(isOwned);
            } else {
                callback.onResult(false);
            }
        }).addOnFailureListener(e -> callback.onResult(false));
    }

    interface OnStyleOwnershipChecked {
        void onResult(boolean owned);
    }

    private int getStyleResource(String styleName) {
        switch (styleName) {
            case "forest_valley": return R.drawable.style_1;
            case "candy_land": return R.drawable.style_2;
            case "space_adventure": return R.drawable.style_3;
            case "desert_town": return R.drawable.style_4;
            case "enchanted_forest": return R.drawable.style_5;
            case "lake_paradise": return R.drawable.style_6;
            default: return R.drawable.style_1;
        }
    }

    private void updateAllCards() {
        // Get current owned styles and selected style from Firebase
        userRef.get().addOnSuccessListener(document -> {
            if (document.exists()) {
                String ownedStyles = document.getString("ownedStyles");
                String selectedStyle = document.getString("selectedStyle");
                
                // Update each card's state
                updateCardState("forest_valley", true, selectedStyle); // Default style
                updateCardState("candy_land", ownedStyles != null && ownedStyles.contains("candy_land"), selectedStyle);
                updateCardState("space_adventure", ownedStyles != null && ownedStyles.contains("space_adventure"), selectedStyle);
                updateCardState("desert_town", ownedStyles != null && ownedStyles.contains("desert_town"), selectedStyle);
                updateCardState("enchanted_forest", ownedStyles != null && ownedStyles.contains("enchanted_forest"), selectedStyle);
                updateCardState("lake_paradise", ownedStyles != null && ownedStyles.contains("lake_paradise"), selectedStyle);
            }
        });
    }

    private void updateCardState(String styleName, boolean owned, String selectedStyle) {
        // Update selected icon
        ImageView selectedIcon = findViewById(getSelectedIconId(styleName));
        if (selectedIcon != null) {
            selectedIcon.setVisibility(styleName.equals(selectedStyle) ? View.VISIBLE : View.GONE);
        }

        // Update owned status
        TextView ownedStatus = findViewById(getOwnedStatusId(styleName));
        if (ownedStatus != null) {
            ownedStatus.setVisibility(owned ? View.VISIBLE : View.GONE);
        }

        // Update action button
        Button actionButton = findViewById(getActionButtonId(styleName));
        if (actionButton != null) {
            if (owned) {
                actionButton.setText(styleName.equals(selectedStyle) ? "Selected" : "Select");
                actionButton.setEnabled(!styleName.equals(selectedStyle));
            } else {
                actionButton.setText("Buy");
                actionButton.setEnabled(true);
            }
        }
    }

    private String getStyleDisplayName(String styleName) {
        switch (styleName) {
            case "forest_valley": return "Forest Valley";
            case "candy_land": return "Candy Land";
            case "space_adventure": return "Space Adventure";
            case "desert_town": return "Desert Town";
            case "enchanted_forest": return "Enchanted Forest";
            case "lake_paradise": return "Lake Paradise";
            default: return styleName;
        }
    }

    private int getSelectedIconId(String styleName) {
        switch (styleName) {
            case "forest_valley": return R.id.forestValleySelectedIcon;
            case "candy_land": return R.id.candyLandSelectedIcon;
            case "space_adventure": return R.id.spaceAdventureSelectedIcon;
            case "desert_town": return R.id.desertTownSelectedIcon;
            case "enchanted_forest": return R.id.enchantedForestSelectedIcon;
            case "lake_paradise": return R.id.lakeParadiseSelectedIcon;
            default: throw new IllegalArgumentException("Unknown style: " + styleName);
        }
    }

    private int getOwnedStatusId(String styleName) {
        switch (styleName) {
            case "forest_valley": return R.id.forestValleyOwnedStatus;
            case "candy_land": return R.id.candyLandOwnedStatus;
            case "space_adventure": return R.id.spaceAdventureOwnedStatus;
            case "desert_town": return R.id.desertTownOwnedStatus;
            case "enchanted_forest": return R.id.enchantedForestOwnedStatus;
            case "lake_paradise": return R.id.lakeParadiseOwnedStatus;
            default: throw new IllegalArgumentException("Unknown style: " + styleName);
        }
    }

    private int getActionButtonId(String styleName) {
        switch (styleName) {
            case "forest_valley": return R.id.forestValleyActionButton;
            case "candy_land": return R.id.candyLandActionButton;
            case "space_adventure": return R.id.spaceAdventureActionButton;
            case "desert_town": return R.id.desertTownActionButton;
            case "enchanted_forest": return R.id.enchantedForestActionButton;
            case "lake_paradise": return R.id.lakeParadiseActionButton;
            default: throw new IllegalArgumentException("Unknown style: " + styleName);
        }
    }

    private int getPriceContainerId(String styleName) {
        switch (styleName) {
            case "forest_valley": return R.id.forestValleyPriceContainer;
            case "candy_land": return R.id.candyLandPriceContainer;
            case "space_adventure": return R.id.spaceAdventurePriceContainer;
            case "desert_town": return R.id.desertTownPriceContainer;
            case "enchanted_forest": return R.id.enchantedForestPriceContainer;
            case "lake_paradise": return R.id.lakeParadisePriceContainer;
            default: throw new IllegalArgumentException("Unknown style: " + styleName);
        }
    }

    private int getPriceTextId(String styleName) {
        switch (styleName) {
            case "forest_valley": return R.id.forestValleyPriceText;
            case "candy_land": return R.id.candyLandPriceText;
            case "space_adventure": return R.id.spaceAdventurePriceText;
            case "desert_town": return R.id.desertTownPriceText;
            case "enchanted_forest": return R.id.enchantedForestPriceText;
            case "lake_paradise": return R.id.lakeParadisePriceText;
            default: throw new IllegalArgumentException("Unknown style: " + styleName);
        }
    }

    private int getInsufficientFundsId(String styleName) {
        switch (styleName) {
            case "forest_valley": return R.id.forestValleyInsufficientFunds;
            case "candy_land": return R.id.candyLandInsufficientFunds;
            case "space_adventure": return R.id.spaceAdventureInsufficientFunds;
            case "desert_town": return R.id.desertTownInsufficientFunds;
            case "enchanted_forest": return R.id.enchantedForestInsufficientFunds;
            case "lake_paradise": return R.id.lakeParadiseInsufficientFunds;
            default: throw new IllegalArgumentException("Unknown style: " + styleName);
        }
    }
} 