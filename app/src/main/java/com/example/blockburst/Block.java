package com.example.blockburst;

import android.graphics.Color;

public class Block {
    private int x;
    private int y;
    private int color;

    // Constants for block colors
    public static final int YELLOW = Color.parseColor("#FFD700");  // Smashboy
    public static final int BLUE = Color.parseColor("#4169E1");    // Blue Ricky
    public static final int ORANGE = Color.parseColor("#FFA500");  // Orange Ricky
    public static final int PURPLE = Color.parseColor("#9932CC");  // Teewee
    public static final int RED = Color.parseColor("#DC143C");     // Cleveland Z
    public static final int GREEN = Color.parseColor("#32CD32");   // Rhode Island Z
    public static final int CYAN = Color.parseColor("#00CED1");    // Hero

    public Block(int x, int y, int color) {
        this.x = x;
        this.y = y;
        this.color = color;
    }

    // Getters and setters
    public int getX() {
        return x;
    }

    public void setX(int x) {
        this.x = x;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    public int getColor() {
        return color;
    }

    public void setColor(int color) {
        this.color = color;
    }
} 