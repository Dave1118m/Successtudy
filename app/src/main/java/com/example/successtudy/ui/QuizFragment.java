package com.example.successtudy.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.successtudy.R;
import com.example.successtudy.database.AppDatabase;
import com.example.successtudy.database.dao.AppDao;
import com.example.successtudy.database.entity.Note;
import com.example.successtudy.database.entity.Quiz;
import com.example.successtudy.database.entity.UserAnalytics;
import com.example.successtudy.logic.AiQuizGenerator;
import com.example.successtudy.logic.FileStorageHelper;
import com.example.successtudy.logic.GeminiService;
import com.example.successtudy.logic.SessionManager;
import com.example.successtudy.ui.adapter.CourseQuizAdapter;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Professional Quiz Portal Fragment.
 * Features:
 * - Uploaded courses displayed in small square box grid.
 * - Delete course icon available on cards and top active tab.
 * - Fully customizable quiz popup (number of questions e.g. 30, 45 or any count, and types: Choice, True/False, Blank Space, Short Answer).
 * - Professional Quiz Runner (Quiz Time structure with live timer and progress line).
 */
public class QuizFragment extends Fragment {

    // STATE 1: COURSE SELECTION
    private View layoutQuizCourseSelection;
    private CardView cardSelectedCourseTab;
    private TextView tvActiveTabCourseTitle;
    private ImageButton btnDeleteSelectedCourse;
    private Button btnOpenConfigPopup;
    private ProgressBar pbCoursesLoading;
    private View layoutNoCourses;
    private Button btnGoToUpload;
    private RecyclerView rvQuizCourses;

    // STATE 2: ACTIVE PROFESSIONAL QUIZ (QUIZ TIME)
    private View layoutQuizActive;
    private ImageButton btnExitQuiz;
    private TextView tvActiveQuizCourseName;
    private TextView tvQuizTimer;
    private TextView tvQuizProgressIndicator;
    private TextView tvProgressPercent;
    private ProgressBar pbQuizQuestionLine;
    private TextView tvQuestionNumberBadge;
    private TextView tvQuestionText;
    private RadioGroup rgQuizOptions;
    private RadioButton rbOpt1, rbOpt2, rbOpt3, rbOpt4;
    private LinearLayout layoutShortAnswer;
    private EditText etShortAnswerInput;
    private Button btnPrevQuestion, btnNextQuestion;

    // STATE 3: RESULTS
    private View layoutQuizResults;
    private TextView tvResultScore, tvResultFraction, tvResultFeedback, tvResultLevel;
    private CardView cardExcellentReward;
    private Button btnFinishQuiz;

    // Controllers & Data
    private SessionManager sessionManager;
    private AppDao appDao;
    private List<Note> courseList = new ArrayList<>();
    private CourseQuizAdapter courseAdapter;
    private Note selectedCourse = null;

    // Quiz Session State
    private List<AiQuizGenerator.Question> questionList = new ArrayList<>();
    private int[] userSelectedAnswers;
    private String[] userTypedAnswers;
    private int currentQuestionIndex = 0;
    private int secondsRemaining = 0;
    private int totalTimeSeconds = 0;
    private int activeQuizId = -1;

    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (secondsRemaining > 0) {
                secondsRemaining--;
                int minutes = secondsRemaining / 60;
                int seconds = secondsRemaining % 60;
                if (tvQuizTimer != null) {
                    tvQuizTimer.setText(String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds));
                }
                timerHandler.postDelayed(this, 1000);
            } else {
                Toast.makeText(getContext(), "Quiz Time Up! Submitting answers.", Toast.LENGTH_LONG).show();
                finishQuizSession();
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_quiz, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        sessionManager = new SessionManager(requireContext());
        appDao = AppDatabase.getDatabase(requireContext()).appDao();

        // 1. Bind State 1 Views
        layoutQuizCourseSelection = view.findViewById(R.id.layoutQuizCourseSelection);
        cardSelectedCourseTab = view.findViewById(R.id.cardSelectedCourseTab);
        tvActiveTabCourseTitle = view.findViewById(R.id.tvActiveTabCourseTitle);
        btnDeleteSelectedCourse = view.findViewById(R.id.btnDeleteSelectedCourse);
        btnOpenConfigPopup = view.findViewById(R.id.btnOpenConfigPopup);
        pbCoursesLoading = view.findViewById(R.id.pbCoursesLoading);
        layoutNoCourses = view.findViewById(R.id.layoutNoCourses);
        btnGoToUpload = view.findViewById(R.id.btnGoToUpload);
        rvQuizCourses = view.findViewById(R.id.rvQuizCourses);

        // 2. Bind State 2 Views (Quiz Portal)
        layoutQuizActive = view.findViewById(R.id.layoutQuizActive);
        btnExitQuiz = view.findViewById(R.id.btnExitQuiz);
        tvActiveQuizCourseName = view.findViewById(R.id.tvActiveQuizCourseName);
        tvQuizTimer = view.findViewById(R.id.tvQuizTimer);
        tvQuizProgressIndicator = view.findViewById(R.id.tvQuizProgressIndicator);
        tvProgressPercent = view.findViewById(R.id.tvProgressPercent);
        pbQuizQuestionLine = view.findViewById(R.id.pbQuizQuestionLine);
        tvQuestionNumberBadge = view.findViewById(R.id.tvQuestionNumberBadge);
        tvQuestionText = view.findViewById(R.id.tvQuestionText);
        rgQuizOptions = view.findViewById(R.id.rgQuizOptions);
        rbOpt1 = view.findViewById(R.id.rbOpt1);
        rbOpt2 = view.findViewById(R.id.rbOpt2);
        rbOpt3 = view.findViewById(R.id.rbOpt3);
        rbOpt4 = view.findViewById(R.id.rbOpt4);
        layoutShortAnswer = view.findViewById(R.id.layoutShortAnswer);
        etShortAnswerInput = view.findViewById(R.id.etShortAnswerInput);
        btnPrevQuestion = view.findViewById(R.id.btnPrevQuestion);
        btnNextQuestion = view.findViewById(R.id.btnNextQuestion);

        // 3. Bind State 3 Views
        layoutQuizResults = view.findViewById(R.id.layoutQuizResults);
        tvResultLevel = view.findViewById(R.id.tvResultLevel);
        tvResultScore = view.findViewById(R.id.tvResultScore);
        tvResultFraction = view.findViewById(R.id.tvResultFraction);
        tvResultFeedback = view.findViewById(R.id.tvResultFeedback);
        cardExcellentReward = view.findViewById(R.id.cardExcellentReward);
        btnFinishQuiz = view.findViewById(R.id.btnFinishQuiz);

        // Display courses in small square boxes (2 columns grid)
        rvQuizCourses.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        courseAdapter = new CourseQuizAdapter(courseList, new CourseQuizAdapter.OnCourseActionListener() {
            @Override
            public void onCourseSelected(Note note) {
                selectCourse(note);
                showQuizStep1CountDialog(note);
            }

            @Override
            public void onCourseDeleted(Note note) {
                confirmDeleteCourse(note);
            }
        });
        rvQuizCourses.setAdapter(courseAdapter);

        // Delete button on active top tab
        if (btnDeleteSelectedCourse != null) {
            btnDeleteSelectedCourse.setOnClickListener(v -> {
                if (selectedCourse != null) {
                    confirmDeleteCourse(selectedCourse);
                }
            });
        }

        if (btnGoToUpload != null) {
            btnGoToUpload.setOnClickListener(v -> {
                BottomNavigationView bottomNav = requireActivity().findViewById(R.id.bottom_navigation);
                if (bottomNav != null) bottomNav.setSelectedItemId(R.id.nav_upload);
            });
        }

        if (btnOpenConfigPopup != null) {
            btnOpenConfigPopup.setOnClickListener(v -> {
                if (selectedCourse != null) {
                    showQuizStep1CountDialog(selectedCourse);
                }
            });
        }

        if (btnExitQuiz != null) {
            btnExitQuiz.setOnClickListener(v -> promptExitQuiz());
        }

        if (btnPrevQuestion != null) {
            btnPrevQuestion.setOnClickListener(v -> navigatePreviousQuestion());
        }

        if (btnNextQuestion != null) {
            btnNextQuestion.setOnClickListener(v -> navigateNextOrSubmit());
        }

        if (btnFinishQuiz != null) {
            btnFinishQuiz.setOnClickListener(v -> resetToCourseSelection());
        }

        // Load Courses
        loadUploadedCourses();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        timerHandler.removeCallbacks(timerRunnable);
    }

    private void loadUploadedCourses() {
        if (pbCoursesLoading != null) pbCoursesLoading.setVisibility(View.VISIBLE);
        new Thread(() -> {
            List<Note> allNotes = appDao.getAllNotes();
            if (getActivity() == null) return;
            requireActivity().runOnUiThread(() -> {
                if (pbCoursesLoading != null) pbCoursesLoading.setVisibility(View.GONE);
                courseList.clear();
                if (allNotes != null && !allNotes.isEmpty()) {
                    courseList.addAll(allNotes);
                    if (layoutNoCourses != null) layoutNoCourses.setVisibility(View.GONE);
                    if (rvQuizCourses != null) rvQuizCourses.setVisibility(View.VISIBLE);
                } else {
                    if (layoutNoCourses != null) layoutNoCourses.setVisibility(View.VISIBLE);
                    if (rvQuizCourses != null) rvQuizCourses.setVisibility(View.GONE);
                    if (cardSelectedCourseTab != null) cardSelectedCourseTab.setVisibility(View.GONE);
                    selectedCourse = null;
                }
                courseAdapter.notifyDataSetChanged();

                if (getArguments() != null && getArguments().containsKey("preselect_note_id")) {
                    int preselectId = getArguments().getInt("preselect_note_id");
                    for (Note n : courseList) {
                        if (n.id == preselectId) {
                            selectCourse(n);
                            showQuizStep1CountDialog(n);
                            break;
                        }
                    }
                }
            });
        }).start();
    }

    private void selectCourse(Note note) {
        selectedCourse = note;
        if (cardSelectedCourseTab != null && tvActiveTabCourseTitle != null) {
            cardSelectedCourseTab.setVisibility(View.VISIBLE);
            tvActiveTabCourseTitle.setText(note.title);
        }
    }

    private void confirmDeleteCourse(Note note) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Course")
                .setMessage("Are you sure you want to remove '" + note.title + "' and all its generated practice quizzes?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    new Thread(() -> {
                        appDao.deleteQuizzesForNote(note.id);
                        appDao.deleteNoteById(note.id);
                        if (getActivity() == null) return;
                        requireActivity().runOnUiThread(() -> {
                            Toast.makeText(getContext(), "Course deleted", Toast.LENGTH_SHORT).show();
                            if (selectedCourse != null && selectedCourse.id == note.id) {
                                selectedCourse = null;
                                if (cardSelectedCourseTab != null) {
                                    cardSelectedCourseTab.setVisibility(View.GONE);
                                }
                            }
                            loadUploadedCourses();
                        });
                    }).start();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /**
     * Sequential Popup Step 1: Choose Number of Questions
     */
    private void showQuizStep1CountDialog(Note note) {
        if (getContext() == null) return;

        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_quiz_step1_count, null);
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvCourse = dialogView.findViewById(R.id.tvStep1CourseTitle);
        Button btn10 = dialogView.findViewById(R.id.btnCount10);
        Button btn20 = dialogView.findViewById(R.id.btnCount20);
        Button btn30 = dialogView.findViewById(R.id.btnCount30);
        Button btn45 = dialogView.findViewById(R.id.btnCount45);
        EditText etCustomCount = dialogView.findViewById(R.id.etCustomQuestionCount);
        Button btnNext = dialogView.findViewById(R.id.btnStep1Next);
        Button btnCancel = dialogView.findViewById(R.id.btnStep1Cancel);

        tvCourse.setText(note.title);

        btn10.setOnClickListener(v -> etCustomCount.setText("10"));
        btn20.setOnClickListener(v -> etCustomCount.setText("20"));
        btn30.setOnClickListener(v -> etCustomCount.setText("30"));
        btn45.setOnClickListener(v -> etCustomCount.setText("45"));

        btnNext.setOnClickListener(v -> {
            int qCount = 10;
            try {
                String inputStr = etCustomCount.getText().toString().trim();
                if (!inputStr.isEmpty()) {
                    qCount = Integer.parseInt(inputStr);
                    if (qCount <= 0) qCount = 5;
                    if (qCount > 100) qCount = 100;
                }
            } catch (Exception ignored) {}

            dialog.dismiss();
            showQuizStep2TypeDialog(note, qCount);
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    /**
     * Sequential Popup Step 2: Choose Quiz Type
     */
    private void showQuizStep2TypeDialog(Note note, int chosenCount) {
        if (getContext() == null) return;

        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_quiz_step2_type, null);
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvSummary = dialogView.findViewById(R.id.tvStep2Summary);
        RadioGroup rgType = dialogView.findViewById(R.id.rgQuizQuestionType);
        Button btnNext = dialogView.findViewById(R.id.btnStep2Next);
        Button btnBack = dialogView.findViewById(R.id.btnStep2Back);

        tvSummary.setText(chosenCount + " Questions • " + note.title);

        btnNext.setOnClickListener(v -> {
            String quizType = "Choice";
            int typeId = rgType.getCheckedRadioButtonId();
            if (typeId == R.id.rbTypeTrueFalse) quizType = "True / False";
            else if (typeId == R.id.rbTypeBlankSpace) quizType = "Blank Space";
            else if (typeId == R.id.rbTypeShortAnswer) quizType = "Short Answer";

            dialog.dismiss();
            showQuizStep3DifficultyDialog(note, chosenCount, quizType);
        });

        btnBack.setOnClickListener(v -> {
            dialog.dismiss();
            showQuizStep1CountDialog(note);
        });

        dialog.show();
    }

    /**
     * Sequential Popup Step 3: Choose Difficulty Level and Launch Quiz
     */
    private void showQuizStep3DifficultyDialog(Note note, int chosenCount, String chosenType) {
        if (getContext() == null) return;

        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_quiz_step3_difficulty, null);
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvSummary = dialogView.findViewById(R.id.tvStep3Summary);
        RadioGroup rgDiff = dialogView.findViewById(R.id.rgConfigDifficulty);
        Button btnStart = dialogView.findViewById(R.id.btnStep3StartQuiz);
        Button btnBack = dialogView.findViewById(R.id.btnStep3Back);

        tvSummary.setText(chosenCount + " " + chosenType + " Questions • " + note.title);

        btnStart.setOnClickListener(v -> {
            String difficulty = "Medium";
            int diffId = rgDiff.getCheckedRadioButtonId();
            if (diffId == R.id.rbConfigDiffSimple) difficulty = "Simple";
            else if (diffId == R.id.rbConfigDiffDifficult) difficulty = "Difficult";

            dialog.dismiss();
            startQuizSession(note, chosenCount, difficulty, chosenType);
        });

        btnBack.setOnClickListener(v -> {
            dialog.dismiss();
            showQuizStep2TypeDialog(note, chosenCount);
        });

        dialog.show();
    }

    /**
     * Start quiz session with user-customized count, difficulty, and type.
     */
    private void startQuizSession(Note note, int requestedCount, String difficulty, String quizType) {
        Toast.makeText(getContext(), "Generating " + requestedCount + " " + quizType + " questions...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            String extracted = new FileStorageHelper(requireContext()).extractTextFromFile(note.fileUrl);
            String sourceText = (extracted != null && !extracted.isEmpty()) ? extracted : (note.title + " " + note.description);
            String quizJson = GeminiService.generateQuizJson(requireContext(), note.title, sourceText, difficulty, requestedCount, quizType);

            Quiz newQuiz = new Quiz(note.id, note.title + " (" + quizType + " - " + difficulty + ")", difficulty, quizJson);
            long id = appDao.insertQuiz(newQuiz);
            newQuiz.id = (int) id;

            activeQuizId = newQuiz.id;
            questionList = new Gson().fromJson(newQuiz.questionsJson, new TypeToken<List<AiQuizGenerator.Question>>(){}.getType());

            if (getActivity() == null) return;
            requireActivity().runOnUiThread(() -> {
                if (questionList == null || questionList.isEmpty()) {
                    Toast.makeText(getContext(), "Could not create questions. Try another course.", Toast.LENGTH_SHORT).show();
                    return;
                }

                // Initialize tracking arrays
                userSelectedAnswers = new int[questionList.size()];
                Arrays.fill(userSelectedAnswers, -1);
                userTypedAnswers = new String[questionList.size()];
                Arrays.fill(userTypedAnswers, "");

                currentQuestionIndex = 0;
                totalTimeSeconds = questionList.size() * 60; // 1 minute per question
                secondsRemaining = totalTimeSeconds;

                // Switch UI to State 2
                layoutQuizCourseSelection.setVisibility(View.GONE);
                layoutQuizActive.setVisibility(View.VISIBLE);
                layoutQuizResults.setVisibility(View.GONE);

                if (tvActiveQuizCourseName != null) {
                    tvActiveQuizCourseName.setText(note.title);
                }

                // Start Timer
                timerHandler.removeCallbacks(timerRunnable);
                timerHandler.postDelayed(timerRunnable, 1000);

                // Render first question
                renderActiveQuestion();
            });
        }).start();
    }

    private void renderActiveQuestion() {
        if (questionList == null || questionList.isEmpty() || currentQuestionIndex >= questionList.size()) return;

        AiQuizGenerator.Question q = questionList.get(currentQuestionIndex);
        int total = questionList.size();
        int currentNum = currentQuestionIndex + 1;

        if (tvQuizProgressIndicator != null) {
            tvQuizProgressIndicator.setText("Question " + currentNum + " of " + total);
        }

        int percent = (currentNum * 100) / total;
        if (tvProgressPercent != null) {
            tvProgressPercent.setText(percent + "%");
        }

        // The line showing current question progress
        if (pbQuizQuestionLine != null) {
            pbQuizQuestionLine.setProgress(percent);
        }

        if (tvQuestionNumberBadge != null) {
            tvQuestionNumberBadge.setText("QUESTION " + currentNum);
        }

        if (tvQuestionText != null) {
            tvQuestionText.setText(q.question);
        }

        // Setup choices vs short-answer/blank-space
        boolean isChoiceOrTF = (q.choices != null && !q.choices.isEmpty());
        if (isChoiceOrTF) {
            rgQuizOptions.setVisibility(View.VISIBLE);
            layoutShortAnswer.setVisibility(View.GONE);

            rgQuizOptions.clearCheck();
            rbOpt1.setVisibility(View.GONE);
            rbOpt2.setVisibility(View.GONE);
            rbOpt3.setVisibility(View.GONE);
            rbOpt4.setVisibility(View.GONE);

            if (q.choices.size() > 0) {
                rbOpt1.setVisibility(View.VISIBLE);
                rbOpt1.setText(q.choices.get(0));
            }
            if (q.choices.size() > 1) {
                rbOpt2.setVisibility(View.VISIBLE);
                rbOpt2.setText(q.choices.get(1));
            }
            if (q.choices.size() > 2) {
                rbOpt3.setVisibility(View.VISIBLE);
                rbOpt3.setText(q.choices.get(2));
            }
            if (q.choices.size() > 3) {
                rbOpt4.setVisibility(View.VISIBLE);
                rbOpt4.setText(q.choices.get(3));
            }

            int prevSelected = userSelectedAnswers[currentQuestionIndex];
            if (prevSelected == 0) rbOpt1.setChecked(true);
            else if (prevSelected == 1) rbOpt2.setChecked(true);
            else if (prevSelected == 2) rbOpt3.setChecked(true);
            else if (prevSelected == 3) rbOpt4.setChecked(true);
        } else {
            rgQuizOptions.setVisibility(View.GONE);
            layoutShortAnswer.setVisibility(View.VISIBLE);

            String prevTyped = userTypedAnswers[currentQuestionIndex];
            etShortAnswerInput.setText(prevTyped != null ? prevTyped : "");
        }

        // Navigation buttons
        if (btnPrevQuestion != null) {
            btnPrevQuestion.setEnabled(currentQuestionIndex > 0);
            btnPrevQuestion.setAlpha(currentQuestionIndex > 0 ? 1.0f : 0.4f);
        }

        if (btnNextQuestion != null) {
            if (currentQuestionIndex == total - 1) {
                btnNextQuestion.setText("Finish Quiz");
            } else {
                btnNextQuestion.setText("Next");
            }
        }
    }

    private void saveCurrentSelection() {
        if (rgQuizOptions.getVisibility() == View.VISIBLE) {
            int checkedId = rgQuizOptions.getCheckedRadioButtonId();
            int selectedIndex = -1;
            if (checkedId == R.id.rbOpt1) selectedIndex = 0;
            else if (checkedId == R.id.rbOpt2) selectedIndex = 1;
            else if (checkedId == R.id.rbOpt3) selectedIndex = 2;
            else if (checkedId == R.id.rbOpt4) selectedIndex = 3;
            userSelectedAnswers[currentQuestionIndex] = selectedIndex;
        } else {
            if (etShortAnswerInput != null) {
                userTypedAnswers[currentQuestionIndex] = etShortAnswerInput.getText().toString().trim();
            }
        }
    }

    private void navigatePreviousQuestion() {
        saveCurrentSelection();
        if (currentQuestionIndex > 0) {
            currentQuestionIndex--;
            renderActiveQuestion();
        }
    }

    private void navigateNextOrSubmit() {
        saveCurrentSelection();
        if (currentQuestionIndex < questionList.size() - 1) {
            currentQuestionIndex++;
            renderActiveQuestion();
        } else {
            finishQuizSession();
        }
    }

    private void finishQuizSession() {
        timerHandler.removeCallbacks(timerRunnable);

        int total = questionList.size();
        int correct = 0;
        for (int i = 0; i < total; i++) {
            AiQuizGenerator.Question q = questionList.get(i);
            if (q.choices != null && !q.choices.isEmpty()) {
                if (userSelectedAnswers[i] == q.correctAnswerIndex) {
                    correct++;
                }
            } else {
                String typed = userTypedAnswers[i];
                if (typed != null && !typed.isEmpty() && q.answerKeyword != null) {
                    if (typed.equalsIgnoreCase(q.answerKeyword.trim()) || typed.toLowerCase().contains(q.answerKeyword.toLowerCase().trim())) {
                        correct++;
                    }
                }
            }
        }

        int scorePercent = total > 0 ? (correct * 100) / total : 0;
        int userId = sessionManager.getCurrentUserId();

        // Save Analytics
        final int finalCorrect = correct;
        new Thread(() -> {
            try {
                UserAnalytics analytics = new UserAnalytics(userId, activeQuizId, scorePercent, totalTimeSeconds - secondsRemaining, System.currentTimeMillis());
                appDao.insertAnalytics(analytics);
            } catch (Exception e) {
                android.util.Log.e("QuizFragment", "Error saving analytics", e);
            }
        }).start();

        // Switch to State 3 (Results)
        layoutQuizCourseSelection.setVisibility(View.GONE);
        layoutQuizActive.setVisibility(View.GONE);
        layoutQuizResults.setVisibility(View.VISIBLE);

        if (tvResultScore != null) {
            tvResultScore.setText(scorePercent + "%");
        }
        if (tvResultFraction != null) {
            tvResultFraction.setText(finalCorrect + " of " + total + " Correct");
        }

        // Determine Level: Poor (<50%), Medium (50-79%), Excellent (>=80%)
        if (scorePercent >= 80) {
            if (tvResultLevel != null) {
                tvResultLevel.setText("🌟 EXCELLENT PERFORMANCE");
                tvResultLevel.setTextColor(getResources().getColor(R.color.teal_glow));
            }
            if (tvResultFeedback != null) {
                tvResultFeedback.setText("Outstanding! You demonstrated true mastery of this course material.");
            }
            if (cardExcellentReward != null) {
                cardExcellentReward.setVisibility(View.VISIBLE);
            }
        } else if (scorePercent >= 50) {
            if (tvResultLevel != null) {
                tvResultLevel.setText("MEDIUM PERFORMANCE");
                tvResultLevel.setTextColor(getResources().getColor(R.color.white));
            }
            if (tvResultFeedback != null) {
                tvResultFeedback.setText("Good effort! You're making solid progress. Keep practicing to reach excellence.");
            }
            if (cardExcellentReward != null) {
                cardExcellentReward.setVisibility(View.GONE);
            }
        } else {
            if (tvResultLevel != null) {
                tvResultLevel.setText("POOR PERFORMANCE");
                tvResultLevel.setTextColor(0xFFFF6B6B); // Soft warning red
            }
            if (tvResultFeedback != null) {
                tvResultFeedback.setText("Needs improvement. Review your study materials thoroughly and retake the quiz.");
            }
            if (cardExcellentReward != null) {
                cardExcellentReward.setVisibility(View.GONE);
            }
        }
    }

    private void promptExitQuiz() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Exit Quiz?")
                .setMessage("Your current quiz progress will not be saved.")
                .setPositiveButton("Exit", (dialog, which) -> resetToCourseSelection())
                .setNegativeButton("Resume", null)
                .show();
    }

    private void resetToCourseSelection() {
        timerHandler.removeCallbacks(timerRunnable);
        layoutQuizCourseSelection.setVisibility(View.VISIBLE);
        layoutQuizActive.setVisibility(View.GONE);
        layoutQuizResults.setVisibility(View.GONE);
        loadUploadedCourses();
    }
}
