package com.example.blockburst;

import android.app.Service;
import android.content.Intent;
import android.media.MediaPlayer;
import android.os.IBinder;
import android.content.SharedPreferences;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class BackgroundMusicService extends Service {
    private MediaPlayer mediaPlayer;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private static final String TAG = "BackgroundMusicService";

    @Override
    public void onCreate() {
        super.onCreate();
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        
        // Initialize MediaPlayer with your background music
        mediaPlayer = MediaPlayer.create(this, R.raw.background_music);
        mediaPlayer.setLooping(true); // Loop the music
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            switch (intent.getAction()) {
                case "PLAY":
                    if (!mediaPlayer.isPlaying()) {
                        checkBgmSettingAndPlay();
                    }
                    break;
                case "PAUSE":
                    if (mediaPlayer.isPlaying()) {
                        mediaPlayer.pause();
                    }
                    break;
                case "TOGGLE":
                    if (mediaPlayer.isPlaying()) {
                        mediaPlayer.pause();
                    } else {
                        checkBgmSettingAndPlay();
                    }
                    break;
            }
        }
        return START_STICKY;
    }

    private void checkBgmSettingAndPlay() {
        if (mAuth.getCurrentUser() != null) {
            db.collection("users").document(mAuth.getCurrentUser().getUid())
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists() && document.getBoolean("bgmEnabled") != null) {
                        boolean bgmEnabled = document.getBoolean("bgmEnabled");
                        if (bgmEnabled && !mediaPlayer.isPlaying()) {
                            mediaPlayer.start();
                        }
                    }
                });
        } else {
            // If user is not logged in, check local preferences
            SharedPreferences prefs = getSharedPreferences("game_settings", MODE_PRIVATE);
            boolean bgmEnabled = prefs.getBoolean("bgmEnabled", true);
            if (bgmEnabled && !mediaPlayer.isPlaying()) {
                mediaPlayer.start();
            }
        }
    }

    @Override
    public void onDestroy() {
        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.release();
            mediaPlayer = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
} 