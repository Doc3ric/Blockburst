package com.example.blockburst;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.ProgressBar;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.ListenerRegistration;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import android.widget.ImageButton;

public class LeaderboardActivity extends AppCompatActivity {
    private RecyclerView leaderboardRecyclerView;
    private LeaderboardAdapter adapter;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private List<LeaderboardEntry> leaderboardEntries;
    private TabLayout tabLayout;
    private ProgressBar loadingSpinner;
    private TextView emptyStateText;
    private ListenerRegistration leaderboardListener;
    private SwipeRefreshLayout swipeRefresh;
    private ImageButton refreshButton;
    private int currentTab = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leaderboard);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();
        leaderboardEntries = new ArrayList<>();

        // Initialize views
        leaderboardRecyclerView = findViewById(R.id.leaderboardRecyclerView);
        tabLayout = findViewById(R.id.tabLayout);
        loadingSpinner = findViewById(R.id.loadingSpinner);
        emptyStateText = findViewById(R.id.emptyStateText);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        refreshButton = findViewById(R.id.refreshButton);
        
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        refreshButton.setOnClickListener(v -> refreshLeaderboard());

        // Setup RecyclerView
        adapter = new LeaderboardAdapter(leaderboardEntries);
        leaderboardRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        leaderboardRecyclerView.setAdapter(adapter);

        // Setup SwipeRefreshLayout
        swipeRefresh.setColorSchemeColors(getResources().getColor(android.R.color.holo_orange_light));
        swipeRefresh.setOnRefreshListener(this::refreshLeaderboard);

        // Setup TabLayout
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentTab = tab.getPosition();
                loadLeaderboard(currentTab);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
                if (leaderboardListener != null) {
                    leaderboardListener.remove();
                }
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                refreshLeaderboard();
            }
        });

        // Load initial data
        loadLeaderboard(0);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (leaderboardListener != null) {
            leaderboardListener.remove();
        }
    }

    private void showLoading() {
        loadingSpinner.setVisibility(View.VISIBLE);
        leaderboardRecyclerView.setVisibility(View.GONE);
        emptyStateText.setVisibility(View.GONE);
    }

    private void showEmptyState() {
        loadingSpinner.setVisibility(View.GONE);
        leaderboardRecyclerView.setVisibility(View.GONE);
        emptyStateText.setVisibility(View.VISIBLE);
    }

    private void showLeaderboard() {
        loadingSpinner.setVisibility(View.GONE);
        leaderboardRecyclerView.setVisibility(View.VISIBLE);
        emptyStateText.setVisibility(View.GONE);
    }

    private void loadLeaderboard(int tabPosition) {
        showLoading();
        
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        Query query;
        String periodText;
        switch (tabPosition) {
            case 0: // Daily
                cal.add(Calendar.DAY_OF_YEAR, -1);
                periodText = "today";
                query = db.collection("scores")
                        .whereGreaterThan("timestamp", cal.getTimeInMillis())
                        .orderBy("timestamp", Query.Direction.DESCENDING)
                        .orderBy("score", Query.Direction.DESCENDING)
                        .limit(50);
                break;
            case 1: // Weekly
                cal.add(Calendar.WEEK_OF_YEAR, -1);
                periodText = "this week";
                query = db.collection("scores")
                        .whereGreaterThan("timestamp", cal.getTimeInMillis())
                        .orderBy("timestamp", Query.Direction.DESCENDING)
                        .orderBy("score", Query.Direction.DESCENDING)
                        .limit(50);
                break;
            case 2: // Monthly
                cal.add(Calendar.MONTH, -1);
                periodText = "this month";
                query = db.collection("scores")
                        .whereGreaterThan("timestamp", cal.getTimeInMillis())
                        .orderBy("timestamp", Query.Direction.DESCENDING)
                        .orderBy("score", Query.Direction.DESCENDING)
                        .limit(50);
                break;
            default:
                return;
        }

        // Remove previous listener if exists
        if (leaderboardListener != null) {
            leaderboardListener.remove();
        }

        // Add real-time listener
        leaderboardListener = query.addSnapshotListener((queryDocumentSnapshots, e) -> {
            if (e != null) {
                // Check if the error is due to missing index
                if (e.getMessage() != null && e.getMessage().contains("requires an index")) {
                    showEmptyState();
                    emptyStateText.setText("Leaderboard is being prepared. Please try again in a few minutes.");
                } else {
                    showEmptyState();
                    emptyStateText.setText("Error loading leaderboard. Please try again.");
                }
                return;
            }

            if (queryDocumentSnapshots == null || queryDocumentSnapshots.isEmpty()) {
                showEmptyState();
                emptyStateText.setText("No scores recorded " + periodText + " yet!");
                return;
            }

            leaderboardEntries.clear();
            
            // Create a temporary list to sort
            List<LeaderboardEntry> tempEntries = new ArrayList<>();
            
            // First, collect all entries
            for (int i = 0; i < queryDocumentSnapshots.size(); i++) {
                LeaderboardEntry entry = queryDocumentSnapshots.getDocuments().get(i)
                        .toObject(LeaderboardEntry.class);
                if (entry != null) {
                    // Fetch user profile for avatar and name
                    String userId = entry.userId;
                    db.collection("users").document(userId).get()
                        .addOnSuccessListener(userDoc -> {
                            if (userDoc.exists()) {
                                // Update name if available
                                String firstName = userDoc.getString("firstName");
                                if (firstName != null && !firstName.isEmpty()) {
                                    entry.name = firstName;
                                }
                                
                                // Get selected avatar
                                Long selectedAvatar = userDoc.getLong("selectedAvatar");
                                if (selectedAvatar != null) {
                                    entry.selectedAvatar = selectedAvatar.intValue();
                                } else {
                                    entry.selectedAvatar = 1; // Default avatar
                                }
                                adapter.notifyDataSetChanged();
                            }
                        });
                    tempEntries.add(entry);
                }
            }
            
            // Sort by score in descending order
            tempEntries.sort((a, b) -> Integer.compare(b.score, a.score));
            
            // Assign ranks and add to final list
            int rank = 1;
            String currentUserId = mAuth.getCurrentUser() != null ? mAuth.getCurrentUser().getUid() : "";
            
            for (LeaderboardEntry entry : tempEntries) {
                entry.rank = rank++;
                entry.isCurrentUser = entry.userId.equals(currentUserId);
                leaderboardEntries.add(entry);
            }

            showLeaderboard();
            adapter.notifyDataSetChanged();
        });
    }

    private void refreshLeaderboard() {
        if (leaderboardListener != null) {
            leaderboardListener.remove();
        }
        loadLeaderboard(currentTab);
    }

    private static class LeaderboardAdapter extends RecyclerView.Adapter<LeaderboardAdapter.ViewHolder> {
        private final List<LeaderboardEntry> entries;

        LeaderboardAdapter(List<LeaderboardEntry> entries) {
            this.entries = entries;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_leaderboard, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            LeaderboardEntry entry = entries.get(position);
            
            // Set avatar based on selectedAvatar
            int avatarResId = getAvatarResourceId(entry.selectedAvatar);
            holder.avatarImage.setImageResource(avatarResId);
            
            // Set rank with star and text
            String rankText;
            int starDrawable;
            int textColor;
            
            switch (entry.rank) {
                case 1:
                    rankText = "1st";
                    starDrawable = R.drawable.star_gold;
                    textColor = 0xFFFFD700; // Gold
                    break;
                case 2:
                    rankText = "2nd";
                    starDrawable = R.drawable.star_silver;
                    textColor = 0xFFC0C0C0; // Silver
                    break;
                case 3:
                    rankText = "3rd";
                    starDrawable = R.drawable.star_bronze;
                    textColor = 0xFFCD7F32; // Bronze
                    break;
                default:
                    rankText = entry.rank + "th";
                    holder.rankStar.setVisibility(View.GONE);
                    holder.rankText.setTextColor(0xFFFFFFFF); // White
                    holder.rankText.setVisibility(View.VISIBLE);
                    holder.rankText.setText(rankText);
                    
                    // Set name and score
                    holder.nameText.setText(entry.name);
                    holder.scoreText.setText(String.valueOf(entry.score));
                    
                    // Highlight current user
                    holder.itemView.setBackgroundResource(entry.isCurrentUser ? 
                        R.drawable.leaderboard_current_user_background : 
                        android.R.color.transparent);
                    return;
            }
            
            // For top 3 ranks
            holder.rankStar.setVisibility(View.VISIBLE);
            holder.rankStar.setImageResource(starDrawable);
            holder.rankText.setVisibility(View.VISIBLE);
            holder.rankText.setText(rankText);
            holder.rankText.setTextColor(textColor);
            
            // Set name and score
            holder.nameText.setText(entry.name);
            holder.scoreText.setText(String.valueOf(entry.score));
            
            // Highlight current user
            holder.itemView.setBackgroundResource(entry.isCurrentUser ? 
                R.drawable.leaderboard_current_user_background : 
                android.R.color.transparent);
        }

        private int getAvatarResourceId(int avatarNumber) {
            switch (avatarNumber) {
                case 1: return R.drawable.woman;
                case 2: return R.drawable.man;
                case 3: return R.drawable.meerkat;
                case 4: return R.drawable.womann;
                case 5: return R.drawable.mann;
                default: return R.drawable.woman;
            }
        }

        @Override
        public int getItemCount() {
            return entries.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView rankText;
            ImageView rankStar;
            TextView nameText;
            TextView scoreText;
            ImageView avatarImage;

            ViewHolder(View view) {
                super(view);
                rankText = view.findViewById(R.id.rankText);
                rankStar = view.findViewById(R.id.rankStar);
                nameText = view.findViewById(R.id.nameText);
                scoreText = view.findViewById(R.id.scoreText);
                avatarImage = view.findViewById(R.id.avatarImage);
            }
        }
    }

    public static class LeaderboardEntry {
        public String userId;
        public String name;
        public int score;
        public long timestamp;
        public int rank;
        public boolean isCurrentUser;
        public int selectedAvatar = 1; // Default to first avatar

        public LeaderboardEntry() {} // Required for Firestore

        public LeaderboardEntry(String userId, String name, int score, long timestamp) {
            this.userId = userId;
            this.name = name;
            this.score = score;
            this.timestamp = timestamp;
        }
    }
} 