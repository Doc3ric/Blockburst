package com.example.blockburst;

import android.graphics.Color;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.view.ViewGroup;
import androidx.constraintlayout.widget.ConstraintLayout;
import android.animation.ObjectAnimator;
import android.view.animation.AccelerateDecelerateInterpolator;
import androidx.core.view.ViewCompat;
import android.widget.Button;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.widget.GridLayout;
import android.util.Log;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.SetOptions;

import androidx.appcompat.app.AppCompatActivity;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity implements View.OnTouchListener,
    SettingsDialog.OnHomeClickListener, 
    SettingsDialog.OnRetryClickListener,
    ProfileDialog.OnProfileUpdateListener {
    private static final String TAG = "MainActivity";
    private GameBoardView gameBoard;
    private TextView scoreText;
    private TextView largeScoreText;
    private TextView coinsText;
    private PieceView piece1;
    private PieceView piece2;
    private PieceView piece3;
    private ImageButton settingsButton;
    private PieceView dragShadow;
    private ConstraintLayout rootLayout;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    
    private int score = 0;
    private int coins = 0;
    private PieceView currentDragPiece;
    private float dragStartX, dragStartY;
    private View dragView;
    private boolean allPiecesUsed = false;
    private float lastX, lastY;
    private static final float DRAG_SMOOTHING = 1.0f;
    private static final long ANIMATION_DURATION = 50;
    private static final int FRAME_DELAY = 0;
    private long lastFrameTime = 0;
    private boolean isSnapping = false;
    private boolean isDragging = false;
    private float dragOffsetX, dragOffsetY;
    private View gameBackground;
    private GridLayout gameGrid;
    private BroadcastReceiver styleChangeReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Start background music service
        Intent musicIntent = new Intent(this, BackgroundMusicService.class);
        musicIntent.setAction("PLAY");
        startService(musicIntent);

        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Initialize views
        rootLayout = findViewById(R.id.main);
        // Enable hardware acceleration at the root
        rootLayout.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        gameBoard = findViewById(R.id.gameBoard);
        scoreText = findViewById(R.id.scoreText);
        largeScoreText = findViewById(R.id.largeScoreText);
        coinsText = findViewById(R.id.coinsText);
        piece1 = findViewById(R.id.piece1);
        piece2 = findViewById(R.id.piece2);
        piece3 = findViewById(R.id.piece3);
        settingsButton = findViewById(R.id.settingsButton);
        gameBackground = findViewById(R.id.gameBackground);
        gameGrid = findViewById(R.id.gameGrid);

        // Set up touch listeners
        piece1.setOnTouchListener(this);
        piece2.setOnTouchListener(this);
        piece3.setOnTouchListener(this);

        // Set up settings button
        settingsButton.setOnClickListener(v -> showSettingsDialog());

        // Apply text shadow to score displays
        float shadowRadius = 3f;
        float shadowDx = 1f;
        float shadowDy = 1f;
        int shadowColor = Color.parseColor("#80000000");
        scoreText.setShadowLayer(shadowRadius, shadowDx, shadowDy, shadowColor);
        largeScoreText.setShadowLayer(shadowRadius * 2, shadowDx * 2, shadowDy * 2, shadowColor);

        // Register style change receiver
        styleChangeReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent.getAction().equals("com.example.blockburst.STYLE_CHANGED")) {
                    String styleResource = intent.getStringExtra("style_resource");
                    if (styleResource != null) {
                        int resourceId = getResources().getIdentifier(
                            styleResource.replace("@drawable/", ""),
                            "drawable",
                            getPackageName()
                        );
                        gameBackground.setBackgroundResource(resourceId);
                    }
                }
            }
        };
        
        IntentFilter filter = new IntentFilter("com.example.blockburst.STYLE_CHANGED");
        registerReceiver(styleChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        
        // Load selected style and setup realtime listeners
        if (mAuth.getCurrentUser() != null) {
            DocumentReference userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
            
            // Initial style load and realtime style updates
            userRef.get().addOnSuccessListener(document -> {
                if (document.exists()) {
                    String selectedStyle = document.getString("selectedStyle");
                    if (selectedStyle != null) {
                        String styleResource = getStyleResource(selectedStyle);
                        int resourceId = getResources().getIdentifier(
                            styleResource.replace("@drawable/", ""),
                            "drawable",
                            getPackageName()
                        );
                        gameBackground.setBackgroundResource(resourceId);
                    }
                }
            });
            
            // Add realtime listener for both style and best score changes
            userRef.addSnapshotListener((document, error) -> {
                if (error != null) {
                    Log.w(TAG, "Listen failed.", error);
                    return;
                }

                if (document != null && document.exists()) {
                    // Update style
                    String selectedStyle = document.getString("selectedStyle");
                    if (selectedStyle != null) {
                        String styleResource = getStyleResource(selectedStyle);
                        int resourceId = getResources().getIdentifier(
                            styleResource.replace("@drawable/", ""),
                            "drawable",
                            getPackageName()
                        );
                        gameBackground.setBackgroundResource(resourceId);
                    }
                    
                    // Update best score in real-time
                    Long bestScore = document.getLong("bestScore");
                    if (bestScore != null) {
                        // Update any UI elements that show the best score
                        runOnUiThread(() -> {
                            TextView bestScoreText = findViewById(R.id.bestScoreText);
                            if (bestScoreText != null) {
                                bestScoreText.setText(String.valueOf(bestScore));
                            }
                        });
                    }
                }
            });
        }

        startNewGame();
        setupSettingsButton();
    }

    private String getStyleResource(String styleName) {
        switch (styleName) {
            case "forest_valley": return "@drawable/style_1";
            case "candy_land": return "@drawable/style_2";
            case "space_adventure": return "@drawable/style_3";
            case "desert_town": return "@drawable/style_4";
            case "enchanted_forest": return "@drawable/style_5";
            case "lake_paradise": return "@drawable/style_6";
            default: return "@drawable/style_1";
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (styleChangeReceiver != null) {
            unregisterReceiver(styleChangeReceiver);
        }
    }

    private void startNewGame() {
        // Reset score and state
        score = 0;
        updateScore();
        allPiecesUsed = false;
        
        // Clear the game board first
        if (gameBoard != null) {
            gameBoard.clearBoard();
        }
        
        // Reset drag state
        isDragging = false;
        isSnapping = false;
        currentDragPiece = null;
        dragView = null;
        removeDragShadow();
        
        // Reset and initialize pieces
        java.util.List<Integer> pieceTypes = new java.util.ArrayList<>();
        for (int i = 0; i < 7; i++) pieceTypes.add(i);
        java.util.Collections.shuffle(pieceTypes);
        if (piece1 != null) {
            piece1.setUsed(false);
            piece1.setVisibility(View.VISIBLE);
            piece1.setPiece(pieceTypes.get(0));
        }
        if (piece2 != null) {
            piece2.setUsed(false);
            piece2.setVisibility(View.VISIBLE);
            piece2.setPiece(pieceTypes.get(1));
        }
        if (piece3 != null) {
            piece3.setUsed(false);
            piece3.setVisibility(View.VISIBLE);
            piece3.setPiece(pieceTypes.get(2));
        }
        
        // Hide any preview
        if (gameBoard != null) {
            gameBoard.hidePreview();
        }

        // Check initial game state
        checkGameOver();
    }

    private void updateScore() {
        scoreText.setText(String.valueOf(score));
        largeScoreText.setText(String.valueOf(score));
    }

    public void addScore(int points) {
        score += points;
        updateScore();
    }

    public void addCoins(int amount) {
        // Cap the amount to maximum 20 coins per transaction as per Firestore rules
        int cappedAmount = Math.min(amount, 20);
        coins += cappedAmount;
        updateCoins();
        
        // Update coins in Firebase
        if (mAuth.getCurrentUser() != null) {
            DocumentReference userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
            userRef.get().addOnSuccessListener(document -> {
                if (document.exists()) {
                    Long currentCoins = document.getLong("totalCoins");
                    int totalCoins = currentCoins != null ? currentCoins.intValue() : 0;
                    // Ensure coins don't go below 0
                    int newTotal = Math.max(0, totalCoins + cappedAmount);
                    userRef.update("totalCoins", newTotal);
                }
            });
        }
    }

    private void updateCoins() {
        if (coinsText != null) {
            // Animate the text change
            if (coinsText.getAnimation() != null) {
                coinsText.getAnimation().cancel();
            }

            // Scale up animation
            android.animation.AnimatorSet animSet = new android.animation.AnimatorSet();
            android.animation.ObjectAnimator scaleX = android.animation.ObjectAnimator.ofFloat(coinsText, "scaleX", 1f, 1.2f, 1f);
            android.animation.ObjectAnimator scaleY = android.animation.ObjectAnimator.ofFloat(coinsText, "scaleY", 1f, 1.2f, 1f);
            
            animSet.playTogether(scaleX, scaleY);
            animSet.setDuration(300);
            animSet.setInterpolator(new android.view.animation.OvershootInterpolator());
            
            // Update the text and start animation
            coinsText.setText(String.valueOf(coins));
            animSet.start();

            // Animate the coin icon
            ImageView coinIcon = findViewById(R.id.coinIcon);
            if (coinIcon != null) {
                android.animation.ObjectAnimator rotation = android.animation.ObjectAnimator.ofFloat(coinIcon, "rotation", 0f, 360f);
                rotation.setDuration(500);
                rotation.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
                rotation.start();
            }

            // Show floating coins animation
            showFloatingCoins();
        }
    }

    private void showFloatingCoins() {
        // Create a floating coin animation at a random position on the game board
        ImageView floatingCoin = new ImageView(this);
        floatingCoin.setImageResource(R.drawable.ic_coin);
        floatingCoin.setColorFilter(Color.parseColor("#FFD700"));
        
        ConstraintLayout.LayoutParams params = new ConstraintLayout.LayoutParams(
            48, // width
            48  // height
        );
        floatingCoin.setLayoutParams(params);
        rootLayout.addView(floatingCoin);

        // Get the target position (coins display)
        int[] targetPos = new int[2];
        coinsText.getLocationInWindow(targetPos);

        // Random starting position near the game board
        int[] boardPos = new int[2];
        gameBoard.getLocationInWindow(boardPos);
        float startX = boardPos[0] + (float)(Math.random() * gameBoard.getWidth());
        float startY = boardPos[1] + (float)(Math.random() * gameBoard.getHeight());

        // Set initial position
        floatingCoin.setX(startX);
        floatingCoin.setY(startY);
        floatingCoin.setAlpha(0f);

        // Create animation
        android.animation.AnimatorSet animSet = new android.animation.AnimatorSet();

        // Fade in
        android.animation.ObjectAnimator fadeIn = android.animation.ObjectAnimator.ofFloat(floatingCoin, "alpha", 0f, 1f);
        fadeIn.setDuration(200);

        // Move to target
        android.animation.ObjectAnimator moveX = android.animation.ObjectAnimator.ofFloat(floatingCoin, "x", startX, targetPos[0]);
        android.animation.ObjectAnimator moveY = android.animation.ObjectAnimator.ofFloat(floatingCoin, "y", startY, targetPos[1]);
        
        // Fade out at the end
        android.animation.ObjectAnimator fadeOut = android.animation.ObjectAnimator.ofFloat(floatingCoin, "alpha", 1f, 0f);
        fadeOut.setDuration(200);

        // Rotation
        android.animation.ObjectAnimator rotation = android.animation.ObjectAnimator.ofFloat(floatingCoin, "rotation", 0f, 360f);

        // Play the animations in sequence
        animSet.play(fadeIn)
            .before(moveX)
            .before(moveY);
        animSet.play(moveX)
            .with(moveY)
            .with(rotation);
        animSet.play(fadeOut)
            .after(moveX);

        // Set overall duration
        animSet.setDuration(800);
        animSet.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());

        // Remove the view when animation is done
        animSet.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                rootLayout.removeView(floatingCoin);
            }
        });

        // Start animation
        animSet.start();
    }

    private void createDragShadow(PieceView source) {
        if (source == null || isDragging) return;
        
        removeDragShadow();
        isDragging = true;

        try {
            dragShadow = new PieceView(this);
            dragShadow.setPiece(source.getPieceType());
            dragShadow.setTag("drag_shadow");
            
            dragShadow.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            dragShadow.setWillNotDraw(false);
            
            float cellSize = gameBoard.getCellSize();
            Block[][] blocks = source.getBlocks();
            if (blocks == null || blocks.length == 0) {
                removeDragShadow();
                return;
            }
            
            int shadowSize = (int) (cellSize * Math.max(blocks.length, blocks[0].length));
            
            ConstraintLayout.LayoutParams params = new ConstraintLayout.LayoutParams(
                shadowSize,
                shadowSize
            );
            dragShadow.setLayoutParams(params);
            dragShadow.setAlpha(0.8f);
            
            // Calculate exact touch offset from piece center
            int[] sourceLocation = new int[2];
            source.getLocationInWindow(sourceLocation);
            dragOffsetX = dragStartX - (sourceLocation[0] + source.getWidth() / 2f);
            dragOffsetY = dragStartY - (sourceLocation[1] + source.getHeight() / 2f);
            
            // Position exactly under touch point
            dragShadow.setTranslationX(dragStartX - shadowSize / 2f);
            dragShadow.setTranslationY(dragStartY - shadowSize / 2f);
            
            rootLayout.addView(dragShadow);
            
            lastX = dragStartX;
            lastY = dragStartY;
            
        } catch (Exception e) {
            removeDragShadow();
        }
    }

    private void updateDragShadowPosition(float rawX, float rawY) {
        if (dragShadow == null || !isDragging) return;
        
        try {
            float shadowWidth = dragShadow.getWidth();
            float shadowHeight = dragShadow.getHeight();
            
            // Direct positioning - no smoothing for real-time response
            dragShadow.setTranslationX(rawX - shadowWidth / 2f);
            dragShadow.setTranslationY(rawY - shadowHeight / 2f);
            
            lastX = rawX;
            lastY = rawY;
        } catch (Exception e) {
            removeDragShadow();
        }
    }

    private void removeDragShadow() {
        isDragging = false;
        if (dragShadow != null) {
            try {
                rootLayout.removeView(dragShadow);
            } catch (Exception e) {
                // Ignore removal errors
            }
            dragShadow = null;
        }
    }

    private void animatePieceToBoard(PieceView piece, float targetX, float targetY) {
        int[] pieceLocation = new int[2];
        piece.getLocationInWindow(pieceLocation);
        
        float startX = pieceLocation[0];
        float startY = pieceLocation[1];
        
        // Create and start X animation
        ObjectAnimator animX = ObjectAnimator.ofFloat(piece, "translationX", 
            piece.getTranslationX(), targetX - startX);
        
        // Create and start Y animation
        ObjectAnimator animY = ObjectAnimator.ofFloat(piece, "translationY", 
            piece.getTranslationY(), targetY - startY);
        
        // Configure animations
        animX.setDuration(200);
        animY.setDuration(200);
        animX.setInterpolator(new AccelerateDecelerateInterpolator());
        animY.setInterpolator(new AccelerateDecelerateInterpolator());
        
        // Start animations
        animX.start();
        animY.start();
    }

    private Block[][] rotatePiece(Block[][] piece) {
        if (piece == null || piece.length == 0) return piece;
        
        int rows = piece.length;
        int cols = piece[0].length;
        Block[][] rotated = new Block[cols][rows];
        
        // Rotate 90 degrees clockwise
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (piece[r][c] != null) {
                    rotated[c][rows - 1 - r] = new Block(
                        c,  // New x coordinate
                        rows - 1 - r,  // New y coordinate
                        piece[r][c].getColor()
                    );
                }
            }
        }
        return rotated;
    }

    private boolean canPlacePieceAnywhere(Block[][] piece) {
        if (piece == null || gameBoard == null) return false;
        
        int boardHeight = GameBoardView.getBoardHeight();
        int boardWidth = GameBoardView.getBoardWidth();
        
        // Try all four rotations
        Block[][] currentPiece = piece;
        for (int rotation = 0; rotation < 4; rotation++) {
            if (currentPiece == null) break;
            
            // Get dimensions for current rotation
            int pieceHeight = currentPiece.length;
            int pieceWidth = currentPiece[0].length;
            
            // First, find the actual bounds of non-null blocks in the piece
            int minPieceX = pieceWidth, maxPieceX = 0;
            int minPieceY = pieceHeight, maxPieceY = 0;
            int totalBlocks = 0;
            
            // Count blocks and find bounds
            for (int y = 0; y < pieceHeight; y++) {
                for (int x = 0; x < pieceWidth; x++) {
                    if (currentPiece[y][x] != null) {
                        minPieceX = Math.min(minPieceX, x);
                        maxPieceX = Math.max(maxPieceX, x);
                        minPieceY = Math.min(minPieceY, y);
                        maxPieceY = Math.max(maxPieceY, y);
                        totalBlocks++;
                    }
                }
            }
            
            // Skip if piece is empty
            if (totalBlocks == 0) continue;
            
            // Try every valid position on the board
            for (int y = -minPieceY; y <= boardHeight - maxPieceY - 1; y++) {
                for (int x = -minPieceX; x <= boardWidth - maxPieceX - 1; x++) {
                    if (gameBoard.canPlaceBlocksAt(currentPiece, x, y)) {
                        return true;
                    }
                }
            }
            
            // Rotate for next iteration
            currentPiece = rotatePiece(currentPiece);
        }
        return false;
    }

    private boolean isZOrSPiece(Block[][] piece) {
        if (piece == null || piece.length < 2 || piece[0].length < 3) return false;
        
        // Check for Z piece pattern
        boolean isZPattern = false;
        boolean isSPattern = false;
        
        // Check first row for Z pattern (two blocks)
        int firstRowCount = 0;
        for (int x = 0; x < piece[0].length; x++) {
            if (piece[0][x] != null) firstRowCount++;
        }
        
        // Check second row for Z pattern (two blocks)
        int secondRowCount = 0;
        for (int x = 0; x < piece[1].length; x++) {
            if (piece[1][x] != null) secondRowCount++;
        }
        
        if (firstRowCount == 2 && secondRowCount == 2) {
            // Check Z pattern alignment
            int firstStart = -1, secondStart = -1;
            for (int x = 0; x < piece[0].length; x++) {
                if (piece[0][x] != null) {
                    firstStart = x;
                    break;
                }
            }
            for (int x = 0; x < piece[1].length; x++) {
                if (piece[1][x] != null) {
                    secondStart = x;
                    break;
                }
            }
            
            if (firstStart != -1 && secondStart != -1) {
                isZPattern = (secondStart > firstStart);
                isSPattern = (firstStart > secondStart);
            }
        }
        
        return isZPattern || isSPattern;
    }

    private boolean validateZSPlacement(Block[][] piece, int gridX, int gridY) {
        int boardHeight = GameBoardView.getBoardHeight();
        int boardWidth = GameBoardView.getBoardWidth();
        
        // Check each cell that would be placed
        for (int y = 0; y < piece.length; y++) {
            for (int x = 0; x < piece[0].length; x++) {
                if (piece[y][x] != null) {
                    int boardX = gridX + x;
                    int boardY = gridY + y;
                    
                    // Skip if out of bounds
                    if (boardX < 0 || boardX >= boardWidth || 
                        boardY < 0 || boardY >= boardHeight) {
                        continue;
                    }
                    
                    // Count blocked sides
                    int blockedSides = 0;
                    
                    // Check left
                    if (boardX == 0 || (boardX > 0 && !gameBoard.isCellEmpty(boardX - 1, boardY))) {
                        blockedSides++;
                    }
                    // Check right
                    if (boardX == boardWidth - 1 || (boardX < boardWidth - 1 && !gameBoard.isCellEmpty(boardX + 1, boardY))) {
                        blockedSides++;
                    }
                    // Check above
                    if (boardY == 0 || (boardY > 0 && !gameBoard.isCellEmpty(boardX, boardY - 1))) {
                        blockedSides++;
                    }
                    // Check below
                    if (boardY == boardHeight - 1 || (boardY < boardHeight - 1 && !gameBoard.isCellEmpty(boardX, boardY + 1))) {
                        blockedSides++;
                    }
                    
                    // For Z/S pieces, we need at least one side free for valid placement
                    if (blockedSides >= 3) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private int countNonNullBlocks(Block[][] piece) {
        if (piece == null) return 0;
        int count = 0;
        for (Block[] row : piece) {
            for (Block block : row) {
                if (block != null) {
                    count++;
                }
            }
        }
        return count;
    }

    private void resetPieces() {
        try {
            if (isFinishing()) {
                return;
            }

            // Reset pieces with enhanced animation
            if (piece1 != null) {
                piece1.setUsed(false);
                piece1.setVisibility(View.VISIBLE);
                piece1.setAlpha(0f);
                piece1.setScaleX(0.8f);
                piece1.setScaleY(0.8f);
                piece1.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(400)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                    .start();
            }
            
            if (piece2 != null) {
                piece2.setUsed(false);
                piece2.setVisibility(View.VISIBLE);
                piece2.setAlpha(0f);
                piece2.setScaleX(0.8f);
                piece2.setScaleY(0.8f);
                piece2.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(400)
                    .setStartDelay(100)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                    .start();
            }
            
            if (piece3 != null) {
                piece3.setUsed(false);
                piece3.setVisibility(View.VISIBLE);
                piece3.setAlpha(0f);
                piece3.setScaleX(0.8f);
                piece3.setScaleY(0.8f);
                piece3.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(400)
                    .setStartDelay(200)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                    .start();
            }

            // Set randomized piece types for each round
            java.util.List<Integer> pieceTypes = new java.util.ArrayList<>();
            for (int i = 0; i < 7; i++) pieceTypes.add(i);
            java.util.Collections.shuffle(pieceTypes);
            if (piece1 != null) piece1.setPiece(pieceTypes.get(0));
            if (piece2 != null) piece2.setPiece(pieceTypes.get(1));
            if (piece3 != null) piece3.setPiece(pieceTypes.get(2));
            
            allPiecesUsed = false;
        } catch (Exception e) {
            // If reset fails, try to recover by restarting
            startNewGame();
        }
    }

    private void snapToGrid(float rawX, float rawY, boolean animate) {
        if (dragShadow == null || !isDragging || isSnapping) return;

        try {
            int[] boardLocation = new int[2];
            gameBoard.getLocationOnScreen(boardLocation);
            
            float cellSize = gameBoard.getCellSize();
            float relativeX = rawX - boardLocation[0];
            float relativeY = rawY - boardLocation[1];
            
            Block[][] blocks = currentDragPiece.getBlocks();
            if (blocks == null) return;
            
            int pieceSizeX = blocks[0].length;
            int pieceSizeY = blocks.length;
            
            // Calculate grid position with better centering
            int gridX = Math.round((relativeX - (pieceSizeX * cellSize / 2)) / cellSize);
            int gridY = Math.round((relativeY - (pieceSizeY * cellSize / 2)) / cellSize);
            
            // Calculate final position
            float snapX = boardLocation[0] + gridX * cellSize + (pieceSizeX * cellSize / 2);
            float snapY = boardLocation[1] + gridY * cellSize + (pieceSizeY * cellSize / 2);

            if (animate) {
                isSnapping = true;
                
                float startX = dragShadow.getTranslationX();
                float startY = dragShadow.getTranslationY();
                float targetX = snapX - dragShadow.getWidth() / 2;
                float targetY = snapY - dragShadow.getHeight() / 2;
                
                ObjectAnimator animX = ObjectAnimator.ofFloat(dragShadow, "translationX", startX, targetX);
                ObjectAnimator animY = ObjectAnimator.ofFloat(dragShadow, "translationY", startY, targetY);
                
                animX.setDuration(ANIMATION_DURATION);
                animY.setDuration(ANIMATION_DURATION);
                animX.setInterpolator(new AccelerateDecelerateInterpolator());
                animY.setInterpolator(new AccelerateDecelerateInterpolator());
                
                animX.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(android.animation.Animator animation) {
                        isSnapping = false;
                    }
                });
                
                animX.start();
                animY.start();
            } else {
                dragShadow.setTranslationX(snapX - dragShadow.getWidth() / 2);
                dragShadow.setTranslationY(snapY - dragShadow.getHeight() / 2);
            }
        } catch (Exception e) {
            isSnapping = false;
            // If any error occurs during snap, clean up
            removeDragShadow();
            if (dragView != null) {
                dragView.setVisibility(View.VISIBLE);
            }
        }
    }

    private void placePiece(float rawX, float rawY) {
        if (currentDragPiece == null || currentDragPiece.getBlocks() == null) return;
        
        try {
            // Get exact board position
            int[] boardLocation = new int[2];
            gameBoard.getLocationOnScreen(boardLocation);
            
            float cellSize = gameBoard.getCellSize();
            Block[][] blocks = currentDragPiece.getBlocks();
            
            // Calculate grid position based on touch point
            float relativeX = rawX - boardLocation[0];
            float relativeY = rawY - boardLocation[1];
            
            // Calculate grid coordinates accounting for piece size
            int gridX = Math.round((relativeX - (blocks[0].length * cellSize / 2)) / cellSize);
            int gridY = Math.round((relativeY - (blocks.length * cellSize / 2)) / cellSize);
            
            if (gameBoard.canPlaceBlocksAt(blocks, gridX, gridY)) {
                // Place the piece first
                gameBoard.placePiece(blocks, gridX, gridY);
                
                // Mark the piece as used
                currentDragPiece.setUsed(true);
                
                // Fade out the drag shadow with completion handler
                if (dragShadow != null) {
                    dragShadow.animate()
                        .alpha(0f)
                        .setDuration(ANIMATION_DURATION)
                        .withEndAction(() -> {
                            removeDragShadow();
                            // Post the game over check with a small delay to ensure UI updates
                            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                                if (!isFinishing()) {
                                    forceCheckGameOver();
                                }
                            }, 100);
                        })
                        .start();
                } else {
                    // If no shadow, still delay the game over check
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                        if (!isFinishing()) {
                            forceCheckGameOver();
                        }
                    }, 100);
                }
            } else {
                // Return to original position if can't place
                returnPieceToOrigin();
            }
        } catch (Exception e) {
            returnPieceToOrigin();
        }
    }

    private void forceCheckGameOver() {
        // Skip if any component is null or activity is finishing
        if (piece1 == null || piece2 == null || piece3 == null || gameBoard == null || isFinishing()) {
            return;
        }

        // Run on main thread to ensure UI state is consistent
        runOnUiThread(() -> {
            try {
                // Check if any unused piece can be placed anywhere on the board
                boolean canPlaceAny = false;

                // Only check pieces that aren't used
                if (!piece1.isUsed()) {
                    Block[][] blocks1 = piece1.getBlocks();
                    // Try every position on the board
                    for (int y = -blocks1.length; y < GameBoardView.getBoardHeight(); y++) {
                        for (int x = -blocks1[0].length; x < GameBoardView.getBoardWidth(); x++) {
                            if (gameBoard.canPlaceBlocksAt(blocks1, x, y)) {
                                canPlaceAny = true;
                                break;
                            }
                        }
                        if (canPlaceAny) break;
                    }
                }

                if (!canPlaceAny && !piece2.isUsed()) {
                    Block[][] blocks2 = piece2.getBlocks();
                    // Try every position on the board
                    for (int y = -blocks2.length; y < GameBoardView.getBoardHeight(); y++) {
                        for (int x = -blocks2[0].length; x < GameBoardView.getBoardWidth(); x++) {
                            if (gameBoard.canPlaceBlocksAt(blocks2, x, y)) {
                                canPlaceAny = true;
                                break;
                            }
                        }
                        if (canPlaceAny) break;
                    }
                }

                if (!canPlaceAny && !piece3.isUsed()) {
                    Block[][] blocks3 = piece3.getBlocks();
                    // Try every position on the board
                    for (int y = -blocks3.length; y < GameBoardView.getBoardHeight(); y++) {
                        for (int x = -blocks3[0].length; x < GameBoardView.getBoardWidth(); x++) {
                            if (gameBoard.canPlaceBlocksAt(blocks3, x, y)) {
                                canPlaceAny = true;
                                break;
                            }
                        }
                        if (canPlaceAny) break;
                    }
                }

                // If no unused piece can be placed anywhere, game over
                if (!canPlaceAny && (!piece1.isUsed() || !piece2.isUsed() || !piece3.isUsed())) {
                    getBestScore(new OnBestScoreLoaded() {
                        @Override
                        public void onResult(int score) {
                            setBestScore(score);
                            showGameOverDialog();
                        }
                    });
                    return;
                }

                // Check if all pieces are used
                boolean allUsed = piece1.isUsed() && piece2.isUsed() && piece3.isUsed();
                if (allUsed) {
                    resetPieces();
                }
            } catch (Exception e) {
                // If any error occurs during check, show game over to prevent stuck state
                showGameOverDialog();
            }
        });
    }

    private void checkGameOver() {
        forceCheckGameOver();
    }

    private void returnPieceToOrigin() {
        if (dragView != null) {
            dragView.setVisibility(View.VISIBLE);
            dragView.setAlpha(0f);
            dragView.animate()
                .alpha(1f)
                .setDuration(200)
                .start();
        }
        
        if (dragShadow != null) {
            // Get the original position
            int[] originalPos = new int[2];
            dragView.getLocationInWindow(originalPos);
            
            // Animate back to original position
            dragShadow.animate()
                .x(originalPos[0])
                .y(originalPos[1])
                .alpha(0f)
                .setDuration(200)
                .setInterpolator(new android.view.animation.OvershootInterpolator(0.8f))
                .withEndAction(() -> {
                    removeDragShadow();
                    // Check if any moves are possible after returning piece
                    checkGameOver();
                })
                .start();
        }
    }

    private boolean canPlaceAnyNextPiece() {
        int nextSet = (int)(score / 100) % 7;
        Block[][] nextPiece1 = PieceView.getBlocksForPieceType((0 + nextSet) % 7);
        Block[][] nextPiece2 = PieceView.getBlocksForPieceType((1 + nextSet) % 7);
        Block[][] nextPiece3 = PieceView.getBlocksForPieceType((2 + nextSet) % 7);

        return canPlacePieceAnywhere(nextPiece1) ||
               canPlacePieceAnywhere(nextPiece2) ||
               canPlacePieceAnywhere(nextPiece3);
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        if (!(v instanceof PieceView)) {
            return false;
        }

        PieceView pieceView = (PieceView) v;
        if (pieceView.isUsed()) {
            return false;
        }

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                lastX = event.getRawX();
                lastY = event.getRawY();
                dragStartX = event.getRawX();
                dragStartY = event.getRawY();
                
                currentDragPiece = pieceView;
                dragView = v;
                
                if (currentDragPiece.getBlocks() == null) {
                    currentDragPiece = null;
                    dragView = null;
                    return false;
                }
                
                createDragShadow(pieceView);
                if (dragShadow != null) {
                    dragView.setVisibility(View.INVISIBLE);
                    return true;
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                if (currentDragPiece == null || !isDragging) {
                    return false;
                }

                try {
                    // Get board location for preview
                    int[] boardLocation = new int[2];
                    gameBoard.getLocationOnScreen(boardLocation);
                    
                    float relativeX = event.getRawX() - boardLocation[0];
                    float relativeY = event.getRawY() - boardLocation[1];
                    
                    Block[][] blocks = currentDragPiece.getBlocks();
                    if (blocks != null) {
                        float cellSize = gameBoard.getCellSize();
                        int gridX = Math.round((relativeX - (blocks[0].length * cellSize / 2)) / cellSize);
                        int gridY = Math.round((relativeY - (blocks.length * cellSize / 2)) / cellSize);
                        
                        // Update position immediately
                        updateDragShadowPosition(event.getRawX(), event.getRawY());
                        
                        // Show preview if valid position
                        if (gameBoard.canPlaceBlocksAt(blocks, gridX, gridY)) {
                            gameBoard.showPreview(blocks, gridX, gridY);
                        } else {
                            gameBoard.hidePreview();
                        }
                    }
                } catch (Exception e) {
                    removeDragShadow();
                    if (dragView != null) {
                        dragView.setVisibility(View.VISIBLE);
                    }
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isDragging) {
                    gameBoard.hidePreview();
                    placePiece(event.getRawX(), event.getRawY());
                } else if (dragView != null) {
                    dragView.setVisibility(View.VISIBLE);
                }
                
                currentDragPiece = null;
                dragView = null;
                isDragging = false;
                break;
        }
        
        return false;
    }

    private void updateDragShadowToPosition(float x, float y) {
        if (dragShadow != null) {
            dragShadow.setX(x);
            dragShadow.setY(y);
        }
    }

    private void showGameOverDialog() {
        runOnUiThread(() -> {
            try {
                if (!isFinishing()) {
                    // Play game over sound
                    SoundManager.getInstance(this).playGameOverSound();

                    android.app.Dialog dialog = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
                    dialog.setContentView(R.layout.game_over_dialog);
                    dialog.setCancelable(false);
                    
                    TextView gameOverTitle = dialog.findViewById(R.id.gameOverTitle);
                    TextView scoreLabel = dialog.findViewById(R.id.scoreLabel);
                    TextView scoreText = dialog.findViewById(R.id.scoreText);
                    TextView bestScoreLabel = dialog.findViewById(R.id.bestScoreLabel);
                    TextView bestScoreText = dialog.findViewById(R.id.bestScoreText);
                    Button playAgainButton = dialog.findViewById(R.id.playAgainButton);
                    
                    if (scoreText != null && bestScoreText != null && playAgainButton != null) {
                        // First, set current score
                        final int currentScore = score;
                        scoreText.setText(String.valueOf(currentScore));
                        
                        if (mAuth.getCurrentUser() != null) {
                            DocumentReference userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
                            
                            // Load existing best score
                            userRef.get().addOnCompleteListener(task -> {
                                if (task.isSuccessful() && task.getResult() != null) {
                                    Long storedBestScore = task.getResult().getLong("bestScore");
                                    int previousBestScore = storedBestScore != null ? storedBestScore.intValue() : 0;
                                    String firstName = task.getResult().getString("firstName");
                                    
                                    // Update the display and Firebase if current score is higher
                                    if (currentScore > previousBestScore) {
                                        bestScoreText.setText(String.valueOf(currentScore));
                                        bestScoreText.setTextColor(getResources().getColor(android.R.color.holo_orange_light));
                                        
                                        // Update Firebase with new best score
                                        Map<String, Object> updates = new HashMap<>();
                                        updates.put("bestScore", currentScore);
                                        userRef.update(updates);
                                    } else {
                                        bestScoreText.setText(String.valueOf(previousBestScore));
                                    }

                                    // Save score to leaderboard
                                    Map<String, Object> scoreData = new HashMap<>();
                                    scoreData.put("userId", mAuth.getCurrentUser().getUid());
                                    scoreData.put("name", firstName != null ? firstName : "Player");
                                    scoreData.put("score", currentScore);
                                    scoreData.put("timestamp", System.currentTimeMillis());
                                    
                                    db.collection("scores").add(scoreData);
                                    
                                    // Update games played count
                                    updateGamesPlayed(userRef);
                                }
                            });
                        } else {
                            // If user is not logged in, just show current score as best score
                            bestScoreText.setText(String.valueOf(currentScore));
                        }
                        
                        // Set up animations
                        android.animation.AnimatorSet animSet = new android.animation.AnimatorSet();
                        
                        // Title animation
                        android.animation.ObjectAnimator titleAlpha = android.animation.ObjectAnimator.ofFloat(gameOverTitle, "alpha", 0f, 1f);
                        android.animation.ObjectAnimator titleY = android.animation.ObjectAnimator.ofFloat(gameOverTitle, "translationY", -50f, 0f);
                        
                        // Score animations
                        android.animation.ObjectAnimator scoreLabelAlpha = android.animation.ObjectAnimator.ofFloat(scoreLabel, "alpha", 0f, 1f);
                        android.animation.ObjectAnimator scoreTextAlpha = android.animation.ObjectAnimator.ofFloat(scoreText, "alpha", 0f, 1f);
                        
                        // Best score animations
                        android.animation.ObjectAnimator bestScoreLabelAlpha = android.animation.ObjectAnimator.ofFloat(bestScoreLabel, "alpha", 0f, 1f);
                        android.animation.ObjectAnimator bestScoreTextAlpha = android.animation.ObjectAnimator.ofFloat(bestScoreText, "alpha", 0f, 1f);
                        
                        // Button animation
                        android.animation.ObjectAnimator buttonAlpha = android.animation.ObjectAnimator.ofFloat(playAgainButton, "alpha", 0f, 1f);
                        
                        // Set up animation sequence
                        animSet.play(titleAlpha).with(titleY);
                        animSet.play(scoreLabelAlpha).after(titleAlpha);
                        animSet.play(scoreTextAlpha).after(scoreLabelAlpha);
                        animSet.play(bestScoreLabelAlpha).after(scoreTextAlpha);
                        animSet.play(bestScoreTextAlpha).after(bestScoreLabelAlpha);
                        animSet.play(buttonAlpha).after(bestScoreTextAlpha);
                        
                        // Configure animation
                        animSet.setDuration(300);
                        animSet.setInterpolator(new android.view.animation.DecelerateInterpolator());
                        
                        // Start animations when dialog is shown
                        dialog.setOnShowListener(dialogInterface -> animSet.start());
                        
                        playAgainButton.setOnClickListener(v -> {
                            dialog.dismiss();
                            startNewGame();
                        });
                        
                        dialog.show();
                    }
                }
            } catch (Exception e) {
                startNewGame();
            }
        });
    }

    private void updateGamesPlayed(DocumentReference userRef) {
        userRef.get().addOnSuccessListener(document -> {
            if (document.exists()) {
                Long currentGames = document.getLong("gamesPlayed");
                int gamesPlayed = currentGames != null ? currentGames.intValue() : 0;
                userRef.update("gamesPlayed", gamesPlayed + 1);
            }
        });
    }

    private void getBestScore(OnBestScoreLoaded callback) {
        if (mAuth.getCurrentUser() != null) {
            db.collection("users").document(mAuth.getCurrentUser().getUid())
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        Long bestScore = document.getLong("bestScore");
                        callback.onResult(bestScore != null ? bestScore.intValue() : 0);
                    } else {
                        callback.onResult(0);
                    }
                })
                .addOnFailureListener(e -> callback.onResult(0));
        } else {
            callback.onResult(0);
        }
    }

    private void setBestScore(int newScore) {
        if (mAuth.getCurrentUser() != null) {
            DocumentReference userRef = db.collection("users").document(mAuth.getCurrentUser().getUid());
            userRef.get().addOnSuccessListener(document -> {
                if (document.exists()) {
                    Long currentBestScore = document.getLong("bestScore");
                    int bestScore = currentBestScore != null ? currentBestScore.intValue() : 0;
                    if (newScore > bestScore) {
                        userRef.update("bestScore", newScore);
                    }
                } else {
                    Map<String, Object> userData = new HashMap<>();
                    userData.put("bestScore", newScore);
                    userData.put("gamesPlayed", 1);
                    userRef.set(userData);
                }
            });
        }
    }

    interface OnBestScoreLoaded {
        void onResult(int score);
    }

    private boolean isTBlock(Block[][] piece) {
        if (piece == null || piece.length < 2 || piece[0].length < 3) return false;
        
        // Count blocks in the piece
        int totalBlocks = 0;
        for (int y = 0; y < piece.length; y++) {
            for (int x = 0; x < piece[0].length; x++) {
                if (piece[y][x] != null) {
                    totalBlocks++;
                }
            }
        }
        
        // T block should have exactly 4 blocks
        if (totalBlocks != 4) return false;
        
        // Check for T pattern in any rotation
        boolean hasCenter = false;
        boolean hasThreeInLine = false;
        
        // Check for center block with three adjacent blocks
        for (int y = 0; y < piece.length; y++) {
            for (int x = 0; x < piece[0].length; x++) {
                if (piece[y][x] != null) {
                    // Count adjacent blocks
                    int adjacentBlocks = 0;
                    
                    // Check left
                    if (x > 0 && piece[y][x-1] != null) adjacentBlocks++;
                    // Check right
                    if (x < piece[0].length-1 && piece[y][x+1] != null) adjacentBlocks++;
                    // Check above
                    if (y > 0 && piece[y-1][x] != null) adjacentBlocks++;
                    // Check below
                    if (y < piece.length-1 && piece[y+1][x] != null) adjacentBlocks++;
                    
                    if (adjacentBlocks == 3) {
                        hasCenter = true;
                    }
                    if (adjacentBlocks >= 2) {
                        hasThreeInLine = true;
                    }
                }
            }
        }
        
        return hasCenter && hasThreeInLine;
    }

    private boolean validateTPlacement(Block[][] piece, int gridX, int gridY) {
        int boardHeight = GameBoardView.getBoardHeight();
        int boardWidth = GameBoardView.getBoardWidth();
        
        // Find the center block position
        int centerX = -1, centerY = -1;
        for (int y = 0; y < piece.length; y++) {
            for (int x = 0; x < piece[0].length; x++) {
                if (piece[y][x] != null && isBlockCenter(piece, x, y)) {
                    centerX = x;
                    centerY = y;
                    break;
                }
            }
            if (centerX != -1) break;
        }
        
        if (centerX == -1 || centerY == -1) return false;
        
        // Convert to board coordinates
        int centerBoardX = gridX + centerX;
        int centerBoardY = gridY + centerY;
        
        // Skip if center is out of bounds
        if (centerBoardX < 0 || centerBoardX >= boardWidth || 
            centerBoardY < 0 || centerBoardY >= boardHeight) {
            return false;
        }
        
        // Count blocked sides around center
        int centerBlockedSides = 0;
        boolean hasValidSpace = false;
        
        // Check left of center
        boolean leftBlocked = centerBoardX == 0 || 
            (centerBoardX > 0 && !gameBoard.isCellEmpty(centerBoardX - 1, centerBoardY));
        if (leftBlocked) centerBlockedSides++;
        
        // Check right of center
        boolean rightBlocked = centerBoardX == boardWidth - 1 || 
            (centerBoardX < boardWidth - 1 && !gameBoard.isCellEmpty(centerBoardX + 1, centerBoardY));
        if (rightBlocked) centerBlockedSides++;
        
        // Check above center
        boolean topBlocked = centerBoardY == 0 || 
            (centerBoardY > 0 && !gameBoard.isCellEmpty(centerBoardX, centerBoardY - 1));
        if (topBlocked) centerBlockedSides++;
        
        // Check below center
        boolean bottomBlocked = centerBoardY == boardHeight - 1 || 
            (centerBoardY < boardHeight - 1 && !gameBoard.isCellEmpty(centerBoardX, centerBoardY + 1));
        if (bottomBlocked) centerBlockedSides++;
        
        // For T piece, center block must have at least 2 free sides
        if (centerBlockedSides > 2) {
            return false;
        }
        
        // Check each non-center block
        for (int y = 0; y < piece.length; y++) {
            for (int x = 0; x < piece[0].length; x++) {
                if (piece[y][x] != null && (x != centerX || y != centerY)) {
                    int boardX = gridX + x;
                    int boardY = gridY + y;
                    
                    // Skip if out of bounds
                    if (boardX < 0 || boardX >= boardWidth || 
                        boardY < 0 || boardY >= boardHeight) {
                        continue;
                    }
                    
                    // Count blocked sides for non-center blocks
                    int blockedSides = 0;
                    
                    // Check left
                    if (boardX == 0 || (boardX > 0 && !gameBoard.isCellEmpty(boardX - 1, boardY))) {
                        blockedSides++;
                    }
                    // Check right
                    if (boardX == boardWidth - 1 || (boardX < boardWidth - 1 && !gameBoard.isCellEmpty(boardX + 1, boardY))) {
                        blockedSides++;
                    }
                    // Check above
                    if (boardY == 0 || (boardY > 0 && !gameBoard.isCellEmpty(boardX, boardY - 1))) {
                        blockedSides++;
                    }
                    // Check below
                    if (boardY == boardHeight - 1 || (boardY < boardHeight - 1 && !gameBoard.isCellEmpty(boardX, boardY + 1))) {
                        blockedSides++;
                    }
                    
                    // Each non-center block must have at least one free side
                    if (blockedSides >= 4) {
                        return false;
                    }
                    
                    // Track if at least one block has a valid space
                    if (blockedSides < 3) {
                        hasValidSpace = true;
                    }
                }
            }
        }
        
        // At least one block must have a valid space to place
        return hasValidSpace;
    }

    private boolean isBlockCenter(Block[][] piece, int x, int y) {
        if (piece == null || y < 0 || y >= piece.length || x < 0 || x >= piece[0].length) {
            return false;
        }
        
        // Count adjacent blocks to determine if this is the center of the T
        int adjacentBlocks = 0;
        
        // Check left
        if (x > 0 && piece[y][x-1] != null) adjacentBlocks++;
        // Check right
        if (x < piece[0].length-1 && piece[y][x+1] != null) adjacentBlocks++;
        // Check above
        if (y > 0 && piece[y-1][x] != null) adjacentBlocks++;
        // Check below
        if (y < piece.length-1 && piece[y+1][x] != null) adjacentBlocks++;
        
        return adjacentBlocks == 3;
    }

    private void setupSettingsButton() {
        ImageButton settingsButton = findViewById(R.id.settingsButton);
        settingsButton.setOnClickListener(v -> showSettingsDialog());
    }

    private void showSettingsDialog() {
        SettingsDialog dialog = new SettingsDialog(this, this, this, this);
        dialog.show();
    }

    @Override
    public void onHomeClick() {
        Intent intent = new Intent(this, HomeActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    public void onRetryClick() {
        startNewGame();
    }

    @Override
    public void onProfileUpdated(int avatarResId, String username) {
        // Update profile information if needed
        updateProfileInfo(avatarResId, username);
    }

    private void updateProfileInfo(int avatarResId, String username) {
        // Update Firebase if user is logged in
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            db.collection("users").document(user.getUid())
                .update("firstName", username)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Profile updated successfully in game");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating profile in game", e);
                    Toast.makeText(this, "Failed to update profile", Toast.LENGTH_SHORT).show();
                });
        }
    }
}