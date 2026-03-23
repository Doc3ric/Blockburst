package com.example.blockburst;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Tetromino {
    private List<Block> blocks;
    private int color;
    private int rotationState;
    private static final Random random = new Random();

    // Different types of tetrominos
    public static final int I_SHAPE = 0;
    public static final int L_SHAPE = 1;
    public static final int J_SHAPE = 2;
    public static final int O_SHAPE = 3;
    public static final int S_SHAPE = 4;
    public static final int T_SHAPE = 5;
    public static final int Z_SHAPE = 6;

    public Tetromino(int type, int initialX, int initialY) {
        blocks = new ArrayList<>();
        rotationState = 0;
        createShape(type, initialX, initialY);
    }

    private void createShape(int type, int initialX, int initialY) {
        switch (type) {
            case I_SHAPE:
                color = Block.BLUE;
                blocks.add(new Block(initialX, initialY, color));
                blocks.add(new Block(initialX, initialY + 1, color));
                blocks.add(new Block(initialX, initialY + 2, color));
                blocks.add(new Block(initialX, initialY + 3, color));
                break;
            case L_SHAPE:
                color = Block.ORANGE;
                blocks.add(new Block(initialX, initialY, color));
                blocks.add(new Block(initialX, initialY + 1, color));
                blocks.add(new Block(initialX, initialY + 2, color));
                blocks.add(new Block(initialX + 1, initialY + 2, color));
                break;
            case O_SHAPE:
                color = Block.YELLOW;
                blocks.add(new Block(initialX, initialY, color));
                blocks.add(new Block(initialX + 1, initialY, color));
                blocks.add(new Block(initialX, initialY + 1, color));
                blocks.add(new Block(initialX + 1, initialY + 1, color));
                break;
            case T_SHAPE:
                color = Block.PURPLE;
                blocks.add(new Block(initialX, initialY, color));
                blocks.add(new Block(initialX - 1, initialY, color));
                blocks.add(new Block(initialX + 1, initialY, color));
                blocks.add(new Block(initialX, initialY + 1, color));
                break;
            default:
                // Default to I_SHAPE
                createShape(I_SHAPE, initialX, initialY);
        }
    }

    public void rotate() {
        if (blocks.isEmpty()) return;

        // Get center block (usually the first block)
        int centerX = blocks.get(0).getX();
        int centerY = blocks.get(0).getY();

        // Rotate each block around the center
        for (Block block : blocks) {
            int x = block.getX() - centerX;
            int y = block.getY() - centerY;
            
            // Rotate 90 degrees clockwise
            int newX = centerX + y;
            int newY = centerY - x;
            
            block.setX(newX);
            block.setY(newY);
        }

        rotationState = (rotationState + 1) % 4;
    }

    public void moveDown() {
        for (Block block : blocks) {
            block.setY(block.getY() + 1);
        }
    }

    public void moveLeft() {
        for (Block block : blocks) {
            block.setX(block.getX() - 1);
        }
    }

    public void moveRight() {
        for (Block block : blocks) {
            block.setX(block.getX() + 1);
        }
    }

    public List<Block> getBlocks() {
        return blocks;
    }

    public static Tetromino createRandom(int initialX, int initialY) {
        return new Tetromino(random.nextInt(7), initialX, initialY);
    }
} 