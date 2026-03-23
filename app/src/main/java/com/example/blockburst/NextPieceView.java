package com.example.blockburst;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class NextPieceView extends View {
    private Paint blockPaint;
    private Paint blockLightPaint;
    private Paint blockDarkPaint;
    private Paint blockShadowPaint;
    private Paint backgroundPaint;
    private RectF blockRect;
    private RectF backgroundRect;
    private Path blockPath;
    private Tetromino piece;
    private float cellSize;
    private static final float BLOCK_PADDING = 2f;
    private static final float BEVEL_SIZE = 4f;
    private static final int GRID_SIZE = 4;

    public NextPieceView(Context context) {
        super(context);
        init();
    }

    public NextPieceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        blockPaint = new Paint();
        blockPaint.setStyle(Paint.Style.FILL);
        
        blockLightPaint = new Paint();
        blockLightPaint.setStyle(Paint.Style.FILL);
        
        blockDarkPaint = new Paint();
        blockDarkPaint.setStyle(Paint.Style.FILL);
        
        blockShadowPaint = new Paint();
        blockShadowPaint.setStyle(Paint.Style.FILL);
        blockShadowPaint.setColor(Color.parseColor("#33000000"));
        
        backgroundPaint = new Paint();
        backgroundPaint.setColor(getResources().getColor(R.color.game_background_darker));
        backgroundPaint.setStyle(Paint.Style.FILL);

        blockRect = new RectF();
        backgroundRect = new RectF();
        blockPath = new Path();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cellSize = Math.min(w, h) / (float) GRID_SIZE;
        backgroundRect.set(0, 0, w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        
        // Draw background panel
        canvas.drawRoundRect(backgroundRect, 8f, 8f, backgroundPaint);
        
        if (piece != null) {
            // Center the piece in the preview
            canvas.save();
            canvas.translate(getWidth() / 2f - (GRID_SIZE * cellSize) / 2f,
                           getHeight() / 2f - (GRID_SIZE * cellSize) / 2f);
            
            for (Block block : piece.getBlocks()) {
                drawBlock(canvas, block.getX(), block.getY(), block.getColor());
            }
            
            canvas.restore();
        }
    }

    private void drawBlock(Canvas canvas, int x, int y, int color) {
        float left = x * cellSize + BLOCK_PADDING;
        float top = y * cellSize + BLOCK_PADDING;
        float right = (x + 1) * cellSize - BLOCK_PADDING;
        float bottom = (y + 1) * cellSize - BLOCK_PADDING;
        
        // Main block body
        blockPaint.setColor(color);
        blockRect.set(left + BEVEL_SIZE, top + BEVEL_SIZE, 
                     right - BEVEL_SIZE, bottom - BEVEL_SIZE);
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
        
        // Shadow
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

    public void setPiece(Tetromino piece) {
        this.piece = piece;
        invalidate();
    }
} 