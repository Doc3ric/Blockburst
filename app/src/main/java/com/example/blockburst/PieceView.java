package com.example.blockburst;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class PieceView extends View {
    private Paint blockPaint;
    private Paint blockLightPaint;
    private Paint blockDarkPaint;
    private Paint blockShadowPaint;
    private Paint backgroundPaint;
    private Paint glowPaint;
    private RectF blockRect;
    private RectF backgroundRect;
    private Path blockPath;
    
    private Block[][] blocks;
    private float cellSize;
    private static final float BLOCK_PADDING = 2f;
    private static final float BEVEL_SIZE = 4f;
    private boolean isUsed = false;
    private int pieceType = -1;
    private float glowAlpha = 0f;
    private android.animation.ValueAnimator glowAnimator;

    public PieceView(Context context) {
        super(context);
        init();
    }

    public PieceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setLayerType(LAYER_TYPE_HARDWARE, null);
        
        blockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blockPaint.setStyle(Paint.Style.FILL);
        blockPaint.setDither(true);
        
        blockLightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blockLightPaint.setStyle(Paint.Style.FILL);
        blockLightPaint.setDither(true);
        
        blockDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blockDarkPaint.setStyle(Paint.Style.FILL);
        blockDarkPaint.setDither(true);
        
        blockShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blockShadowPaint.setStyle(Paint.Style.FILL);
        blockShadowPaint.setColor(Color.parseColor("#33000000"));
        
        backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        backgroundPaint.setColor(getResources().getColor(R.color.game_background_darker));
        backgroundPaint.setStyle(Paint.Style.FILL);

        glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glowPaint.setStyle(Paint.Style.FILL);
        glowPaint.setColor(Color.WHITE);

        blockRect = new RectF();
        backgroundRect = new RectF();
        blockPath = new Path();
        
        // Enable optimizations
        setWillNotDraw(false);
        setDrawingCacheEnabled(true);

        // Start glow animation
        startGlowAnimation();
    }

    private void startGlowAnimation() {
        if (glowAnimator != null) {
            glowAnimator.cancel();
        }

        glowAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f);
        glowAnimator.setDuration(2000);
        glowAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        glowAnimator.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        glowAnimator.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        glowAnimator.addUpdateListener(animation -> {
            glowAlpha = (float) animation.getAnimatedValue() * 0.15f;
            invalidate();
        });
        glowAnimator.start();
    }

    public void setPiece(int type) {
        pieceType = type;
        // Create different piece shapes
        switch (type) {
            case 0: // Smashboy (2x2 square - Yellow)
                blocks = new Block[2][2];
                for (int y = 0; y < 2; y++) {
                    for (int x = 0; x < 2; x++) {
                        blocks[y][x] = new Block(x, y, Block.YELLOW);
                    }
                }
                break;
            case 1: // Hero (4 blocks line - Cyan)
                blocks = new Block[1][4];
                for (int x = 0; x < 4; x++) {
                    blocks[0][x] = new Block(x, 0, Block.CYAN);
                }
                break;
            case 2: // Orange Ricky (L-shape - Orange)
                blocks = new Block[3][2];
                blocks[0][0] = new Block(0, 0, Block.ORANGE);
                blocks[1][0] = new Block(0, 1, Block.ORANGE);
                blocks[2][0] = new Block(0, 2, Block.ORANGE);
                blocks[2][1] = new Block(1, 2, Block.ORANGE);
                break;
            case 3: // Blue Ricky (Mirrored L-shape - Blue)
                blocks = new Block[3][2];
                blocks[0][1] = new Block(1, 0, Block.BLUE);
                blocks[1][1] = new Block(1, 1, Block.BLUE);
                blocks[2][1] = new Block(1, 2, Block.BLUE);
                blocks[2][0] = new Block(0, 2, Block.BLUE);
                break;
            case 4: // Cleveland Z (Z-shape - Red)
                blocks = new Block[2][3];
                blocks[0][0] = new Block(0, 0, Block.RED);
                blocks[0][1] = new Block(1, 0, Block.RED);
                blocks[1][1] = new Block(1, 1, Block.RED);
                blocks[1][2] = new Block(2, 1, Block.RED);
                break;
            case 5: // Rhode Island Z (S-shape - Green)
                blocks = new Block[2][3];
                blocks[1][0] = new Block(0, 1, Block.GREEN);
                blocks[1][1] = new Block(1, 1, Block.GREEN);
                blocks[0][1] = new Block(1, 0, Block.GREEN);
                blocks[0][2] = new Block(2, 0, Block.GREEN);
                break;
            case 6: // Teewee (T-shape - Purple)
                blocks = new Block[2][3];
                blocks[0][1] = new Block(1, 0, Block.PURPLE);
                blocks[1][0] = new Block(0, 1, Block.PURPLE);
                blocks[1][1] = new Block(1, 1, Block.PURPLE);
                blocks[1][2] = new Block(2, 1, Block.PURPLE);
                break;
        }
        isUsed = false;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        
        // Calculate cell size based on the maximum possible piece size (4x4)
        float maxPieceSize = 4f; // Maximum tetromino size
        cellSize = Math.min(w, h) / maxPieceSize;
        backgroundRect.set(0, 0, w, h);
        
        // Ensure hardware acceleration
        if (getLayerType() != LAYER_TYPE_HARDWARE) {
            setLayerType(LAYER_TYPE_HARDWARE, null);
        }
        
        // Build hardware layer
        buildLayer();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (isUsed) {
            if (glowAnimator != null) {
                glowAnimator.cancel();
            }
            return;
        }
        
        // Skip background for drag shadow
        boolean isDragShadow = getTag() instanceof String && ((String)getTag()).equals("drag_shadow");
        if (!isDragShadow) {
            // Draw glow effect
            if (!isUsed && glowAlpha > 0) {
                glowPaint.setAlpha((int)(255 * glowAlpha));
                canvas.drawRoundRect(backgroundRect, 12f, 12f, glowPaint);
            }
            canvas.drawRoundRect(backgroundRect, 8f, 8f, backgroundPaint);
        }
        
        if (blocks != null) {
            // Calculate piece dimensions
            float pieceWidth = blocks[0].length * cellSize;
            float pieceHeight = blocks.length * cellSize;
            
            // Calculate scale factor to fit piece while maintaining aspect ratio
            float scaleX = (getWidth() * 0.8f) / pieceWidth;
            float scaleY = (getHeight() * 0.8f) / pieceHeight;
            float scale = Math.min(scaleX, scaleY);
            
            // Calculate centered position
            float offsetX = (getWidth() - (pieceWidth * scale)) / 2;
            float offsetY = (getHeight() - (pieceHeight * scale)) / 2;
            
            // Apply transformations
            canvas.save();
            canvas.translate(offsetX, offsetY);
            canvas.scale(scale, scale);
            
            // Draw all blocks of the same color together
            for (int color : new int[]{Block.YELLOW, Block.CYAN, Block.ORANGE, Block.BLUE, Block.RED, Block.GREEN, Block.PURPLE}) {
                boolean hasColor = false;
                for (int y = 0; y < blocks.length; y++) {
                    for (int x = 0; x < blocks[y].length; x++) {
                        if (blocks[y][x] != null && blocks[y][x].getColor() == color) {
                            if (!hasColor) {
                                // Set up paint colors once per color
                                blockPaint.setColor(color);
                                blockLightPaint.setColor(getLightColor(color));
                                blockDarkPaint.setColor(getDarkColor(color));
                                hasColor = true;
                            }
                            drawBlockOptimized(canvas, x, y);
                        }
                    }
                }
            }
            
            canvas.restore();
        }
    }

    private void drawBlockOptimized(Canvas canvas, int x, int y) {
        float left = x * cellSize + BLOCK_PADDING;
        float top = y * cellSize + BLOCK_PADDING;
        float right = (x + 1) * cellSize - BLOCK_PADDING;
        float bottom = (y + 1) * cellSize - BLOCK_PADDING;
        
        // Main block body (reuse rect)
        blockRect.set(left + BEVEL_SIZE, top + BEVEL_SIZE, 
                     right - BEVEL_SIZE, bottom - BEVEL_SIZE);
        canvas.drawRect(blockRect, blockPaint);
        
        // Light edge (reuse path)
        blockPath.rewind();
        blockPath.moveTo(left, bottom);
        blockPath.lineTo(left, top);
        blockPath.lineTo(right, top);
        blockPath.lineTo(right - BEVEL_SIZE, top + BEVEL_SIZE);
        blockPath.lineTo(left + BEVEL_SIZE, top + BEVEL_SIZE);
        blockPath.lineTo(left + BEVEL_SIZE, bottom - BEVEL_SIZE);
        blockPath.close();
        canvas.drawPath(blockPath, blockLightPaint);
        
        // Dark edge (reuse path)
        blockPath.rewind();
        blockPath.moveTo(right, top);
        blockPath.lineTo(right, bottom);
        blockPath.lineTo(left, bottom);
        blockPath.lineTo(left + BEVEL_SIZE, bottom - BEVEL_SIZE);
        blockPath.lineTo(right - BEVEL_SIZE, bottom - BEVEL_SIZE);
        blockPath.lineTo(right - BEVEL_SIZE, top + BEVEL_SIZE);
        blockPath.close();
        canvas.drawPath(blockPath, blockDarkPaint);
        
        // Shadow (reuse rect)
        canvas.drawRect(left + BEVEL_SIZE, bottom - BEVEL_SIZE/2,
                       right - BEVEL_SIZE, bottom, blockShadowPaint);
    }
    
    private int getLightColor(int baseColor) {
        if (baseColor == Block.YELLOW) return getResources().getColor(R.color.block_yellow_light);
        if (baseColor == Block.BLUE) return getResources().getColor(R.color.block_blue_light);
        if (baseColor == Block.ORANGE) return getResources().getColor(R.color.block_orange_light);
        if (baseColor == Block.PURPLE) return getResources().getColor(R.color.block_purple_light);
        return baseColor;
    }
    
    private int getDarkColor(int baseColor) {
        if (baseColor == Block.YELLOW) return getResources().getColor(R.color.block_yellow_dark);
        if (baseColor == Block.BLUE) return getResources().getColor(R.color.block_blue_dark);
        if (baseColor == Block.ORANGE) return getResources().getColor(R.color.block_orange_dark);
        if (baseColor == Block.PURPLE) return getResources().getColor(R.color.block_purple_dark);
        return baseColor;
    }

    public Block[][] getBlocks() {
        return blocks;
    }

    public void setUsed(boolean used) {
        if (used == isUsed) return; // Skip if state hasn't changed
        
        isUsed = used;
        if (used) {
            // Cancel glow animation if piece is used
            if (glowAnimator != null) {
                glowAnimator.cancel();
                glowAnimator = null;
            }
            setAlpha(0f); // Hide the piece immediately
            animate()
                .alpha(0f)
                .setDuration(200)
                .start();
        } else {
            // Reset piece appearance and restart glow
            setAlpha(1f);
            startGlowAnimation();
        }
        invalidate();
    }

    public boolean isUsed() {
        return isUsed;
    }

    public float getCellSize() {
        return cellSize;
    }

    public int getPieceType() {
        return pieceType;
    }

    public static Block[][] getBlocksForPieceType(int type) {
        Block[][] blocks;
        switch (type) {
            case 0: // Smashboy (2x2 square - Yellow)
                blocks = new Block[2][2];
                blocks[0][0] = new Block(0, 0, Block.YELLOW);
                blocks[0][1] = new Block(1, 0, Block.YELLOW);
                blocks[1][0] = new Block(0, 1, Block.YELLOW);
                blocks[1][1] = new Block(1, 1, Block.YELLOW);
                break;
            case 1: // Hero (4-block line - Cyan)
                blocks = new Block[1][4];
                blocks[0][0] = new Block(0, 0, Block.CYAN);
                blocks[0][1] = new Block(1, 0, Block.CYAN);
                blocks[0][2] = new Block(2, 0, Block.CYAN);
                blocks[0][3] = new Block(3, 0, Block.CYAN);
                break;
            case 2: // Orange Ricky (L-shape - Orange)
                blocks = new Block[2][3];
                blocks[0][0] = new Block(0, 0, Block.ORANGE);
                blocks[1][0] = new Block(0, 1, Block.ORANGE);
                blocks[1][1] = new Block(1, 1, Block.ORANGE);
                blocks[1][2] = new Block(2, 1, Block.ORANGE);
                break;
            case 3: // Blue Ricky (mirrored L-shape - Blue)
                blocks = new Block[2][3];
                blocks[0][2] = new Block(2, 0, Block.BLUE);
                blocks[1][0] = new Block(0, 1, Block.BLUE);
                blocks[1][1] = new Block(1, 1, Block.BLUE);
                blocks[1][2] = new Block(2, 1, Block.BLUE);
                break;
            case 4: // Cleveland Z (Z-shape - Red)
                blocks = new Block[2][3];
                blocks[0][0] = new Block(0, 0, Block.RED);
                blocks[0][1] = new Block(1, 0, Block.RED);
                blocks[1][1] = new Block(1, 1, Block.RED);
                blocks[1][2] = new Block(2, 1, Block.RED);
                break;
            case 5: // Rhode Island Z (S-shape - Green)
                blocks = new Block[2][3];
                blocks[1][0] = new Block(0, 1, Block.GREEN);
                blocks[1][1] = new Block(1, 1, Block.GREEN);
                blocks[0][1] = new Block(1, 0, Block.GREEN);
                blocks[0][2] = new Block(2, 0, Block.GREEN);
                break;
            case 6: // Teewee (T-shape - Purple)
                blocks = new Block[2][3];
                blocks[0][1] = new Block(1, 0, Block.PURPLE);
                blocks[1][0] = new Block(0, 1, Block.PURPLE);
                blocks[1][1] = new Block(1, 1, Block.PURPLE);
                blocks[1][2] = new Block(2, 1, Block.PURPLE);
                break;
            default:
                blocks = new Block[0][0];
                break;
        }
        return blocks;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (glowAnimator != null) {
            glowAnimator.cancel();
            glowAnimator = null;
        }
    }
} 