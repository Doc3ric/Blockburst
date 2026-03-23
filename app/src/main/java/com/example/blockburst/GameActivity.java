package com.example.blockburst;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;

public class GameActivity extends AppCompatActivity {
    private BroadcastReceiver styleChangeReceiver;
    private View gameBackground;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);
        
        // Initialize game background view
        gameBackground = findViewById(R.id.gameBackground);
        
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
        
        registerReceiver(styleChangeReceiver, new IntentFilter("com.example.blockburst.STYLE_CHANGED"));
        
        // Load saved style if any
        SharedPreferences gamePrefs = getSharedPreferences("game_data", MODE_PRIVATE);
        String savedStyle = gamePrefs.getString("selected_style", null);
        if (savedStyle != null) {
            String styleResource = getStyleResource(savedStyle);
            int resourceId = getResources().getIdentifier(
                styleResource.replace("@drawable/", ""),
                "drawable",
                getPackageName()
            );
            gameBackground.setBackgroundResource(resourceId);
        }
        
        // ... rest of existing code ...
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
    
    // ... rest of existing code ...
} 