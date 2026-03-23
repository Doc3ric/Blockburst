package com.example.blockburst;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class GameBoardView extends View {
    private static final int BOARD_WIDTH = 8;
    private static final int BOARD_HEIGHT = 8;
    private static final float BLOCK_PADDING = 2f;
    private static final float BEVEL_SIZE = 4f;

    private Paint gridPaint;
    private Paint blockPaint;
    private Paint blockLightPaint;
    private Paint blockDarkPaint;
    private Paint previewPaint;
    private Paint backgroundPaint;
    private float cellSize;
    private RectF blockRect;
    private RectF boardRect;
    private Path blockPath;
    
    private Block[][] board;
    private Block[][] previewBlocks;
    private int previewX = -1, previewY = -1;
    private boolean isDragging = false;
    private float dragStartX, dragStartY;
    private float dragOffsetX, dragOffsetY;

    public GameBoardView(Context context) {
        super(context);
        init();
    }

    public GameBoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        gridPaint = new Paint();
        gridPaint.setColor(getContext().getColor(R.color.grid_line));
        gridPaint.setStyle(Paint.Style.STROKE);

        blockPaint = new Paint();
        blockPaint.setStyle(Paint.Style.FILL);
        
        blockLightPaint = new Paint();
        blockLightPaint.setStyle(Paint.Style.FILL);
        
        blockDarkPaint = new Paint();
        blockDarkPaint.setStyle(Paint.Style.FILL);
        
        previewPaint = new Paint();
        previewPaint.setStyle(Paint.Style.FILL);
        previewPaint.setColor(Color.parseColor("#40FFFFFF")); // Semi-transparent white
        
        backgroundPaint = new Paint();
        backgroundPaint.setColor(getContext().getColor(R.color.game_background_darker));
        backgroundPaint.setStyle(Paint.Style.FILL);

        blockRect = new RectF();
        boardRect = new RectF();
        blockPath = new Path();
        board = new Block[BOARD_HEIGHT][BOARD_WIDTH];
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cellSize = Math.min(w / BOARD_WIDTH, h / BOARD_HEIGHT);
        gridPaint.setStrokeWidth(cellSize / 20f);
        
        // Center the board
        float boardWidth = cellSize * BOARD_WIDTH;
        float boardHeight = cellSize * BOARD_HEIGHT;
        float left = (w - boardWidth) / 2;
        float top = (h - boardHeight) / 2;
        boardRect.set(left, top, left + boardWidth, top + boardHeight);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        
        // Draw board background
        canvas.drawRoundRect(boardRect, 8f, 8f, backgroundPaint);
        
        // Draw grid
        for (int i = 0; i <= BOARD_WIDTH; i++) {
            float x = boardRect.left + i * cellSize;
            canvas.drawLine(x, boardRect.top, x, boardRect.bottom, gridPaint);
        }
        for (int i = 0; i <= BOARD_HEIGHT; i++) {
            float y = boardRect.top + i * cellSize;
            canvas.drawLine(boardRect.left, y, boardRect.right, y, gridPaint);
        }

        // Draw preview blocks if available
        if (previewBlocks != null && previewX >= 0 && previewY >= 0) {
            for (int y = 0; y < previewBlocks.length; y++) {
                for (int x = 0; x < previewBlocks[y].length; x++) {
                    if (previewBlocks[y][x] != null) {
                        int boardX = previewX + x;
                        int boardY = previewY + y;
                        if (boardX >= 0 && boardX < BOARD_WIDTH && 
                            boardY >= 0 && boardY < BOARD_HEIGHT && 
                            board[boardY][boardX] == null) {
                            drawPreviewBlock(canvas, boardX, boardY, previewBlocks[y][x].getColor());
                        }
                    }
                }
            }
        }

        // Draw placed blocks
        for (int y = 0; y < BOARD_HEIGHT; y++) {
            for (int x = 0; x < BOARD_WIDTH; x++) {
                if (board[y][x] != null) {
                    drawBlock(canvas, x, y, board[y][x].getColor());
                }
            }
        }
    }

    private void drawBlock(Canvas canvas, int x, int y, int color) {
        float left = boardRect.left + x * cellSize + BLOCK_PADDING;
        float top = boardRect.top + y * cellSize + BLOCK_PADDING;
        float right = boardRect.left + (x + 1) * cellSize - BLOCK_PADDING;
        float bottom = boardRect.top + (y + 1) * cellSize - BLOCK_PADDING;
        
        // Main block body
        blockPaint.setColor(color);
        blockRect.set(left, top, right, bottom);
        canvas.drawRect(blockRect, blockPaint);
        
        // Light edge (top-left)
        blockPath.reset();
        blockPath.moveTo(left, bottom);
        blockPath.lineTo(left, top);
        blockPath.lineTo(right, top);
        blockPath.lineTo(right - BEVEL_SIZE, top + BEVEL_SIZE);
        blockPath.lineTo(left + BEVEL_SIZE, top + BEVEL_SIZE);
        blockPath.lineTo(left + BEVEL_SIZE, bottom - BEVEL_SIZE);
        blockPath.close();
        
        blockLightPaint.setColor(getLightColor(color));
        canvas.drawPath(blockPath, blockLightPaint);
        
        // Dark edge (bottom-right)
        blockPath.reset();
        blockPath.moveTo(right, top);
        blockPath.lineTo(right, bottom);
        blockPath.lineTo(left, bottom);
        blockPath.lineTo(left + BEVEL_SIZE, bottom - BEVEL_SIZE);
        blockPath.lineTo(right - BEVEL_SIZE, bottom - BEVEL_SIZE);
        blockPath.lineTo(right - BEVEL_SIZE, top + BEVEL_SIZE);
        blockPath.close();
        
        blockDarkPaint.setColor(getDarkColor(color));
        canvas.drawPath(blockPath, blockDarkPaint);
    }

    private void drawPreviewBlock(Canvas canvas, int x, int y, int color) {
        float left = boardRect.left + x * cellSize + BLOCK_PADDING;
        float top = boardRect.top + y * cellSize + BLOCK_PADDING;
        float right = boardRect.left + (x + 1) * cellSize - BLOCK_PADDING;
        float bottom = boardRect.top + (y + 1) * cellSize - BLOCK_PADDING;
        
        // Create a glowing effect for the preview
        previewPaint.setColor(Color.parseColor("#80" + Integer.toHexString(color).substring(2)));
        blockRect.set(left, top, right, bottom);
        canvas.drawRect(blockRect, previewPaint);
        
        // Add a subtle outline
        previewPaint.setStyle(Paint.Style.STROKE);
        previewPaint.setStrokeWidth(2f);
        previewPaint.setColor(Color.parseColor("#FFFFFF"));
        canvas.drawRect(blockRect, previewPaint);
        previewPaint.setStyle(Paint.Style.FILL);
    }

    private int getLightColor(int baseColor) {
        if (baseColor == Block.YELLOW) return getContext().getColor(R.color.block_yellow_light);
        if (baseColor == Block.BLUE) return getContext().getColor(R.color.block_blue_light);
        if (baseColor == Block.ORANGE) return getContext().getColor(R.color.block_orange_light);
        if (baseColor == Block.PURPLE) return getContext().getColor(R.color.block_purple_light);
        return baseColor;
    }
    
    private int getDarkColor(int baseColor) {
        if (baseColor == Block.YELLOW) return getContext().getColor(R.color.block_yellow_dark);
        if (baseColor == Block.BLUE) return getContext().getColor(R.color.block_blue_dark);
        if (baseColor == Block.ORANGE) return getContext().getColor(R.color.block_orange_dark);
        if (baseColor == Block.PURPLE) return getContext().getColor(R.color.block_purple_dark);
        return baseColor;
    }

    public boolean tryPlaceBlocks(Block[][] blocks, int gridX, int gridY) {
        // Check if the position is valid
        for (int y = 0; y < blocks.length; y++) {
            for (int x = 0; x < blocks[y].length; x++) {
                if (blocks[y][x] != null) {
                    int boardX = gridX + x;
                    int boardY = gridY + y;
                    if (boardX < 0 || boardX >= BOARD_WIDTH ||
                        boardY < 0 || boardY >= BOARD_HEIGHT ||
                        board[boardY][boardX] != null) {
                        return false;
                    }
                }
            }
        }
        
        // Place the blocks
        for (int y = 0; y < blocks.length; y++) {
            for (int x = 0; x < blocks[y].length; x++) {
                if (blocks[y][x] != null) {
                    board[gridY + y][gridX + x] = blocks[y][x];
                }
            }
        }
        
        checkLines();
        invalidate();
        return true;
    }

    private void checkLines() {
        // Check rows
        for (int y = 0; y < BOARD_HEIGHT; y++) {
            boolean rowFull = true;
            for (int x = 0; x < BOARD_WIDTH; x++) {
                if (board[y][x] == null) {
                    rowFull = false;
                    break;
                }
            }
            if (rowFull) {
                clearRow(y);
            }
        }
        
        // Check columns
        for (int x = 0; x < BOARD_WIDTH; x++) {
            boolean colFull = true;
            for (int y = 0; y < BOARD_HEIGHT; y++) {
                if (board[y][x] == null) {
                    colFull = false;
                    break;
                }
            }
            if (colFull) {
                clearColumn(x);
            }
        }
    }

    private void clearRow(int row) {
        // Count blocks to be cleared
        int blocksCleared = 0;
        for (int x = 0; x < BOARD_WIDTH; x++) {
            if (board[row][x] != null) {
                blocksCleared++;
            }
            board[row][x] = null;
        }
        
        // Play burst sound
        SoundManager.getInstance(getContext()).playBurstSound();
        
        // Notify score and coins increase
        if (getContext() instanceof MainActivity) {
            MainActivity activity = (MainActivity) getContext();
            activity.addScore(BOARD_WIDTH * 10);
            // Give coins based on how many blocks were cleared in the row
            // Full row (8 blocks) = 5 coins
            // 6-7 blocks = 3 coins
            // 4-5 blocks = 2 coins
            // 1-3 blocks = 1 coin
            int coinsEarned;
            if (blocksCleared >= 8) coinsEarned = 5;
            else if (blocksCleared >= 6) coinsEarned = 3;
            else if (blocksCleared >= 4) coinsEarned = 2;
            else coinsEarned = 1;
            activity.addCoins(coinsEarned);
        }
    }

    private void clearColumn(int col) {
        // Count blocks to be cleared
        int blocksCleared = 0;
        for (int y = 0; y < BOARD_HEIGHT; y++) {
            if (board[y][col] != null) {
                blocksCleared++;
            }
            board[y][col] = null;
        }
        
        // Play burst sound
        SoundManager.getInstance(getContext()).playBurstSound();
        
        // Notify score and coins increase
        if (getContext() instanceof MainActivity) {
            MainActivity activity = (MainActivity) getContext();
            activity.addScore(BOARD_HEIGHT * 10);
            // Give coins based on how many blocks were cleared in the column
            // Full column (8 blocks) = 5 coins
            // 6-7 blocks = 3 coins
            // 4-5 blocks = 2 coins
            // 1-3 blocks = 1 coin
            int coinsEarned;
            if (blocksCleared >= 8) coinsEarned = 5;
            else if (blocksCleared >= 6) coinsEarned = 3;
            else if (blocksCleared >= 4) coinsEarned = 2;
            else coinsEarned = 1;
            activity.addCoins(coinsEarned);
        }
    }

    public boolean isCellEmpty(int x, int y) {
        return x >= 0 && x < BOARD_WIDTH && y >= 0 && y < BOARD_HEIGHT && board[y][x] == null;
    }

    public float getCellSize() {
        return cellSize;
    }

    public float getBoardLeft() {
        return boardRect.left;
    }

    public float getBoardTop() {
        return boardRect.top;
    }

    public void clearBoard() {
        for (int y = 0; y < BOARD_HEIGHT; y++) {
            for (int x = 0; x < BOARD_WIDTH; x++) {
                board[y][x] = null;
            }
        }
        invalidate();
    }

    public boolean hasValidMoves() {
        // Check each empty cell for possible piece placements
        for (int y = 0; y < BOARD_HEIGHT; y++) {
            for (int x = 0; x < BOARD_WIDTH; x++) {
                // Check 2x2 square
                if (canPlacePiece(x, y, 2, 2)) {
                    return true;
                }
                // Check vertical 4-block line
                if (canPlacePiece(x, y, 1, 4)) {
                    return true;
                }
                // Check vertical 3-block line
                if (canPlacePiece(x, y, 1, 3)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean canPlacePiece(int startX, int startY, int width, int height) {
        if (startX + width > BOARD_WIDTH || startY + height > BOARD_HEIGHT) {
            return false;
        }
        
        for (int y = startY; y < startY + height; y++) {
            for (int x = startX; x < startX + width; x++) {
                if (board[y][x] != null) {
                    return false;
                }
            }
        }
        return true;
    }

    public void showPreview(Block[][] blocks, int gridX, int gridY) {
        this.previewBlocks = blocks;
        this.previewX = gridX;
        this.previewY = gridY;
        invalidate();
    }

    public void hidePreview() {
        this.previewBlocks = null;
        this.previewX = -1;
        this.previewY = -1;
        invalidate();
    }

    public boolean canPlaceBlocksAt(Block[][] blocks, int gridX, int gridY) {
        if (blocks == null) return false;
        
        // First count total blocks in the piece
        int totalBlocks = 0;
        int validPlacements = 0;
        
        // First pass: count blocks and check if any are in valid positions
        for (int y = 0; y < blocks.length; y++) {
            for (int x = 0; x < blocks[y].length; x++) {
                if (blocks[y][x] != null) {
                    totalBlocks++;
                    int boardX = gridX + x;
                    int boardY = gridY + y;
                    
                    if (boardX >= 0 && boardX < BOARD_WIDTH && 
                        boardY >= 0 && boardY < BOARD_HEIGHT) {
                        validPlacements++;
                    }
                }
            }
        }
        
        // If no blocks to place or not all blocks can be placed within bounds, return false
        if (totalBlocks == 0 || validPlacements != totalBlocks) return false;
        
        // Second pass: check for overlaps
        for (int y = 0; y < blocks.length; y++) {
            for (int x = 0; x < blocks[y].length; x++) {
                if (blocks[y][x] != null) {
                    int boardX = gridX + x;
                    int boardY = gridY + y;
                    
                    // Check if the cell is already occupied
                    if (board[boardY][boardX] != null) {
                        return false;  // Fail if any block would overlap
                    }
                }
            }
        }
        
        // All checks passed
        return true;
    }

    public static int getBoardWidth() {
        return BOARD_WIDTH;
    }

    public static int getBoardHeight() {
        return BOARD_HEIGHT;
    }

    public void placePiece(Block[][] blocks, int gridX, int gridY) {
        if (blocks == null || !canPlaceBlocksAt(blocks, gridX, gridY)) return;
        
        // Place each block on the board
        for (int y = 0; y < blocks.length; y++) {
            for (int x = 0; x < blocks[y].length; x++) {
                if (blocks[y][x] != null) {
                    int boardX = gridX + x;
                    int boardY = gridY + y;
                    if (boardX >= 0 && boardX < BOARD_WIDTH && 
                        boardY >= 0 && boardY < BOARD_HEIGHT) {
                        board[boardY][boardX] = new Block(
                            blocks[y][x].getX(),
                            blocks[y][x].getY(),
                            blocks[y][x].getColor()
                        );
                    }
                }
            }
        }
        
        // Check for completed lines immediately
        checkCompletedLines();
        
        // Refresh the view
        invalidate();
    }

    public void checkCompletedLines() {
        boolean needsRefresh = false;
        
        // Check rows
        for (int y = 0; y < BOARD_HEIGHT; y++) {
            boolean rowComplete = true;
            for (int x = 0; x < BOARD_WIDTH; x++) {
                if (board[y][x] == null) {
                    rowComplete = false;
                    break;
                }
            }
            if (rowComplete) {
                clearRow(y);
                needsRefresh = true;
            }
        }
        
        // Check columns
        for (int x = 0; x < BOARD_WIDTH; x++) {
            boolean colComplete = true;
            for (int y = 0; y < BOARD_HEIGHT; y++) {
                if (board[y][x] == null) {
                    colComplete = false;
                    break;
                }
            }
            if (colComplete) {
                clearColumn(x);
                needsRefresh = true;
            }
        }
        
        if (needsRefresh) {
            invalidate();
        }
    }
} 