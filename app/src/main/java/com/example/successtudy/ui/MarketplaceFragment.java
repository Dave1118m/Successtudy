package com.example.successtudy.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.successtudy.R;
import com.example.successtudy.database.AppDatabase;
import com.example.successtudy.database.dao.AppDao;
import com.example.successtudy.database.entity.Note;
import com.example.successtudy.logic.FileStorageHelper;
import com.example.successtudy.logic.GeminiService;
import com.example.successtudy.ui.adapter.MarketplaceCourseAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Clean Marketplace:
 * - Only keeps actual uploaded materials.
 * - Displays course name and AI Summary button on each card.
 * - When clicking Summary, AI generates the summary on-demand if not already generated, and displays it in a clean popup.
 */
public class MarketplaceFragment extends Fragment {

    private EditText etMarketSearch;
    private Spinner spMarketFilterSubject;
    private RecyclerView rvMarketItems;

    private AppDao appDao;
    private MarketplaceCourseAdapter marketAdapter;
    private List<Note> fullMarketNotes = new ArrayList<>();
    private List<Note> displayedNotes = new ArrayList<>();

    private List<String> filterSubjects = new ArrayList<>();
    private ArrayAdapter<String> spinAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_marketplace, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        appDao = AppDatabase.getDatabase(requireContext()).appDao();

        etMarketSearch = view.findViewById(R.id.etMarketSearch);
        spMarketFilterSubject = view.findViewById(R.id.spMarketFilterSubject);
        rvMarketItems = view.findViewById(R.id.rvMarketItems);

        // Dynamic material filter adapter
        filterSubjects.add("All Materials");
        spinAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, filterSubjects);
        spinAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spMarketFilterSubject.setAdapter(spinAdapter);

        // Grid RecyclerView (2 Columns)
        rvMarketItems.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        marketAdapter = new MarketplaceCourseAdapter(displayedNotes, (note, button) -> handleSummaryClick(note, button));
        rvMarketItems.setAdapter(marketAdapter);

        // Load data
        loadMarketData();

        // Listeners
        spMarketFilterSubject.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                applyFilters();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        etMarketSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        loadMarketData();
    }

    private void loadMarketData() {
        new Thread(() -> {
            List<Note> allNotes = appDao.getAllNotes();
            if (getActivity() == null) return;
            requireActivity().runOnUiThread(() -> {
                fullMarketNotes.clear();
                filterSubjects.clear();
                filterSubjects.add("All Materials");

                if (allNotes != null) {
                    fullMarketNotes.addAll(allNotes);
                    for (Note note : allNotes) {
                        String name = (note.title != null && !note.title.trim().isEmpty()) ? note.title.trim() : note.subject;
                        if (name != null && !name.isEmpty() && !filterSubjects.contains(name)) {
                            filterSubjects.add(name);
                        }
                    }
                }
                spinAdapter.notifyDataSetChanged();
                applyFilters();
            });
        }).start();
    }

    private void applyFilters() {
        String search = etMarketSearch.getText().toString().trim().toLowerCase();
        int subjectPos = spMarketFilterSubject.getSelectedItemPosition();
        String selectedSub = (subjectPos >= 0 && subjectPos < filterSubjects.size())
                ? filterSubjects.get(subjectPos) : "All Materials";

        displayedNotes.clear();
        for (Note note : fullMarketNotes) {
            boolean matchesSearch = search.isEmpty() ||
                    (note.title != null && note.title.toLowerCase().contains(search)) ||
                    (note.description != null && note.description.toLowerCase().contains(search)) ||
                    (note.subject != null && note.subject.toLowerCase().contains(search));

            boolean matchesSubject = "All Materials".equalsIgnoreCase(selectedSub) ||
                    (note.title != null && note.title.equalsIgnoreCase(selectedSub)) ||
                    (note.subject != null && note.subject.equalsIgnoreCase(selectedSub));

            if (matchesSearch && matchesSubject) {
                displayedNotes.add(note);
            }
        }
        marketAdapter.notifyDataSetChanged();
    }

    private void handleSummaryClick(Note note, Button button) {
        if (note.aiSummary != null && !note.aiSummary.trim().isEmpty()) {
            showSummaryDialog(note.title, note.aiSummary);
            return;
        }

        // Generate summary with AI on-demand
        button.setEnabled(false);
        button.setText("Generating...");
        Toast.makeText(getContext(), "AI is reading and summarizing '" + note.title + "'...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            try {
                String extracted = new FileStorageHelper(requireContext()).extractTextFromFile(note.fileUrl);
                String source = (extracted != null && !extracted.isEmpty()) ? extracted : (note.title + " " + note.description);
                String generatedSummary = GeminiService.generateSummary(requireContext(), note.title, note.subject, source);

                note.aiSummary = generatedSummary;
                appDao.updateNote(note);

                if (getActivity() == null) return;
                requireActivity().runOnUiThread(() -> {
                    button.setEnabled(true);
                    button.setText("AI Summary");
                    showSummaryDialog(note.title, generatedSummary);
                });
            } catch (Exception e) {
                android.util.Log.e("MarketplaceFragment", "Error generating summary", e);
                if (getActivity() == null) return;
                requireActivity().runOnUiThread(() -> {
                    button.setEnabled(true);
                    button.setText("AI Summary");
                    Toast.makeText(getContext(), "Could not generate summary", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void showSummaryDialog(String courseTitle, String summaryContent) {
        if (getContext() == null) return;

        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_ai_summary, null);
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvTitle = dialogView.findViewById(R.id.tvSummaryCourseTitle);
        TextView tvContent = dialogView.findViewById(R.id.tvSummaryContent);
        Button btnClose = dialogView.findViewById(R.id.btnSummaryClose);

        tvTitle.setText(courseTitle);
        tvContent.setText(summaryContent);

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }
}
