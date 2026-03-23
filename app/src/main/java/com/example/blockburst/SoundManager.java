package com.example.blockburst;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.content.SharedPreferences;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class SoundManager {
    private static SoundManager instance;
    private SoundPool soundPool;
    private int burstSound;
    private int gameOverSound;
    private boolean soundEnabled = true;
    private Context context;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private SoundManager(Context context) {
        this.context = context.getApplicationContext();
        this.mAuth = FirebaseAuth.getInstance();
        this.db = FirebaseFirestore.getInstance();
        
        // Create AudioAttributes for game sounds
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        // Initialize SoundPool
        soundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(audioAttributes)
                .build();

        // Load sound effects
        burstSound = soundPool.load(context, R.raw.sound, 1);
        gameOverSound = soundPool.load(context, R.raw.game_over, 1);
        
        // Load sound settings
        loadSoundSettings();
    }

    public static SoundManager getInstance(Context context) {
        if (instance == null) {
            instance = new SoundManager(context);
        }
        return instance;
    }

    private void loadSoundSettings() {
        if (mAuth.getCurrentUser() != null) {
            db.collection("users").document(mAuth.getCurrentUser().getUid())
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists() && document.getBoolean("soundEnabled") != null) {
                        soundEnabled = document.getBoolean("soundEnabled");
                    }
                });
        } else {
            SharedPreferences prefs = context.getSharedPreferences("game_settings", Context.MODE_PRIVATE);
            soundEnabled = prefs.getBoolean("soundEnabled", true);
        }
    }

    public void setSoundEnabled(boolean enabled) {
        soundEnabled = enabled;
    }

    public void playBurstSound() {
        if (soundEnabled) {
            soundPool.play(burstSound, 1.0f, 1.0f, 1, 0, 1.0f);
        }
    }

    public void playGameOverSound() {
        if (soundEnabled) {
            soundPool.play(gameOverSound, 1.0f, 1.0f, 1, 0, 1.0f);
        }
    }

    public void release() {
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
        instance = null;
    }
} 