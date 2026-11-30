package com.example.successtudy.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.example.successtudy.R;
import com.example.successtudy.database.AppDatabase;
import com.example.successtudy.database.dao.AppDao;
import com.example.successtudy.database.entity.Note;
import com.example.successtudy.database.entity.UserAnalytics;
import com.example.successtudy.logic.SessionManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.List;
import java.util.Locale;

/**
 * Clean & Minimalist Home Dashboard Fragment:
 * - Top-left avatar icon
 * - Clean title & subtitle
 * - Minimal real dynamic stats row (no mock data)
 * - 3 clean action cards (Upload Notes, Take Quiz, Marketplace)
 */
public class HomeFragment extends Fragment {

    private FrameLayout flUserAvatar;
    private TextView tvUserInitial;

    private TextView tvHomeStreak;
    private TextView tvHomeAvgScore;
    private TextView tvHomeNotesCount;

    private CardView cardUploadNotesHub;
    private CardView cardTakeQuizHub;
    private CardView cardMarketplaceHub;

    private SessionManager sessionManager;
    private AppDao appDao;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        sessionManager = new SessionManager(requireContext());
        appDao = AppDatabase.getDatabase(requireContext()).appDao();

        // Top-left user initial avatar
        flUserAvatar = view.findViewById(R.id.flUserAvatar);
        tvUserInitial = view.findViewById(R.id.tvUserInitial);

        // Learning stats views
        tvHomeStreak = view.findViewById(R.id.tvHomeStreak);
        tvHomeAvgScore = view.findViewById(R.id.tvHomeAvgScore);
        tvHomeNotesCount = view.findViewById(R.id.tvHomeNotesCount);

        // Action cards
        cardUploadNotesHub = view.findViewById(R.id.cardUploadNotesHub);
        cardTakeQuizHub = view.findViewById(R.id.cardTakeQuizHub);
        cardMarketplaceHub = view.findViewById(R.id.cardMarketplaceHub);

        // Configure User Profile & Navigation
        setupUserProfile();

        // Configure Hub Action Cards
        setupActionCards();

        // Load Real Statistics
        refreshDashboardData();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshDashboardData();
    }

    private void setupUserProfile() {
        String userName = sessionManager.getCurrentUserName();
        if (userName != null && !userName.trim().isEmpty()) {
            String initial = userName.trim().substring(0, 1).toUpperCase(Locale.getDefault());
            tvUserInitial.setText(initial);
        } else {
            tvUserInitial.setText("U");
        }

        // Top-left user avatar click navigates to Profile page
        if (flUserAvatar != null) {
            flUserAvatar.setOnClickListener(v -> {
                BottomNavigationView bottomNav = requireActivity().findViewById(R.id.bottom_navigation);
                if (bottomNav != null) {
                    bottomNav.setSelectedItemId(R.id.nav_profile);
                }
            });
        }
    }

    private void setupActionCards() {
        BottomNavigationView bottomNav = requireActivity().findViewById(R.id.bottom_navigation);

        // 1. Upload Note -> redirects directly to UploadNotesFragment
        if (cardUploadNotesHub != null) {
            cardUploadNotesHub.setOnClickListener(v -> {
                if (bottomNav != null) {
                    bottomNav.setSelectedItemId(R.id.nav_upload);
                }
            });
        }

        // 2. Take Practice Quiz -> redirects directly to QuizFragment
        if (cardTakeQuizHub != null) {
            cardTakeQuizHub.setOnClickListener(v -> {
                if (bottomNav != null) {
                    bottomNav.setSelectedItemId(R.id.nav_quiz);
                }
            });
        }

        // 3. Study Marketplace -> redirects directly to MarketplaceFragment
        if (cardMarketplaceHub != null) {
            cardMarketplaceHub.setOnClickListener(v -> {
                if (bottomNav != null) {
                    bottomNav.setSelectedItemId(R.id.nav_marketplace);
                }
            });
        }
    }

    private void refreshDashboardData() {
        int userId = sessionManager.getCurrentUserId();
        new Thread(() -> {
            try {
                List<Note> allNotes = appDao.getAllNotes();
                List<UserAnalytics> analytics = appDao.getAnalyticsForUser(userId);
                float averageScore = appDao.getAverageScoreForUser(userId);

                int notesCount = (allNotes != null) ? allNotes.size() : 0;
                int streakCount = (analytics != null) ? analytics.size() : 0;

                if (getActivity() == null) return;
                requireActivity().runOnUiThread(() -> {
                    // Materials count: real count only
                    if (tvHomeNotesCount != null) {
                        tvHomeNotesCount.setText(String.valueOf(notesCount));
                    }
                    // Streak: real count if present, otherwise 0
                    if (tvHomeStreak != null) {
                        tvHomeStreak.setText(streakCount > 0 ? streakCount + " Days" : "0");
                    }
                    // Average Score: real score if tests were completed, otherwise --
                    if (tvHomeAvgScore != null) {
                        if (averageScore > 0) {
                            tvHomeAvgScore.setText(String.format(Locale.getDefault(), "%.0f%%", averageScore));
                        } else {
                            tvHomeAvgScore.setText("--");
                        }
                    }
                });
            } catch (Exception e) {
                android.util.Log.e("HomeFragment", "Error refreshing dashboard data", e);
            }
        }).start();
    }
}
