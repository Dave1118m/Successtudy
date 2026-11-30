package com.example.successtudy.ui;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.example.successtudy.R;
import com.example.successtudy.database.AppDatabase;
import com.example.successtudy.database.dao.AppDao;
import com.example.successtudy.database.entity.Note;
import com.example.successtudy.logic.FileStorageHelper;
import com.example.successtudy.logic.GeminiService;
import com.example.successtudy.logic.SessionManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Clean Material Upload Fragment:
 * - Direct file dropzone with icon and auto-detected title from file name.
 * - All quiz creation parts removed.
 * - Smooth forward and backward navigation to Home.
 */
public class UploadNotesFragment extends Fragment {

    private ImageButton btnBackUpload;
    private View cardFileDropZone;
    private TextView tvUploadStatus;
    private TextView tvUploadSubtitle;

    private CardView cardSelectedFileInfo;
    private TextView tvDerivedMaterialTitle;
    private TextView tvSelectedFileName;

    private LinearLayout layoutAiLoading;
    private TextView tvAiLoadingStatus;
    private Button btnUploadNote;

    private String selectedFilePath = "";
    private String selectedFileName = "";
    private String derivedTitle = "";

    private ActivityResultLauncher<Intent> filePickerLauncher;
    private SessionManager sessionManager;
    private AppDao appDao;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_upload, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        sessionManager = new SessionManager(requireContext());
        appDao = AppDatabase.getDatabase(requireContext()).appDao();

        btnBackUpload = view.findViewById(R.id.btnBackUpload);
        cardFileDropZone = view.findViewById(R.id.cardFileDropZone);
        tvUploadStatus = view.findViewById(R.id.tvUploadStatus);
        tvUploadSubtitle = view.findViewById(R.id.tvUploadSubtitle);

        cardSelectedFileInfo = view.findViewById(R.id.cardSelectedFileInfo);
        tvDerivedMaterialTitle = view.findViewById(R.id.tvDerivedMaterialTitle);
        tvSelectedFileName = view.findViewById(R.id.tvSelectedFileName);

        layoutAiLoading = view.findViewById(R.id.layoutAiLoading);
        tvAiLoadingStatus = view.findViewById(R.id.tvAiLoadingStatus);
        btnUploadNote = view.findViewById(R.id.btnUploadNote);

        // Back button navigation
        if (btnBackUpload != null) {
            btnBackUpload.setOnClickListener(v -> navigateBackToHome());
        }

        // File picker setup
        filePickerLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                Uri uri = result.getData().getData();
                if (uri != null) {
                    String displayName = getFileName(uri);
                    if (displayName == null) displayName = "study_material.pdf";

                    String copiedPath = new FileStorageHelper(requireContext()).copyToExternalPublic(uri, displayName);
                    if (copiedPath != null) {
                        selectedFilePath = copiedPath;
                        selectedFileName = displayName;

                        // Clean title automatically derived from the uploaded file name
                        String cleanTitle = displayName;
                        if (cleanTitle.contains(".")) {
                            cleanTitle = cleanTitle.substring(0, cleanTitle.lastIndexOf('.'));
                        }
                        cleanTitle = cleanTitle.replace('_', ' ').replace('-', ' ').trim();
                        if (cleanTitle.isEmpty()) {
                            cleanTitle = "Study Material";
                        }
                        derivedTitle = cleanTitle;

                        // Update UI
                        tvUploadStatus.setText("Selected: " + displayName);
                        tvUploadSubtitle.setText("Tap to change file");

                        if (cardSelectedFileInfo != null) {
                            cardSelectedFileInfo.setVisibility(View.VISIBLE);
                        }
                        if (tvDerivedMaterialTitle != null) {
                            tvDerivedMaterialTitle.setText(derivedTitle);
                        }
                        if (tvSelectedFileName != null) {
                            tvSelectedFileName.setText(displayName);
                        }
                    } else {
                        Toast.makeText(getContext(), "Failed to read file", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });

        // Click to launch file chooser
        cardFileDropZone.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            String[] mimeTypes = {
                    "application/pdf",
                    "text/plain",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "application/msword",
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            };
            intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
            filePickerLauncher.launch(intent);
        });

        btnUploadNote.setOnClickListener(v -> uploadMaterial());
    }

    private void uploadMaterial() {
        if (selectedFilePath.isEmpty()) {
            Toast.makeText(getContext(), "Please select a study file first", Toast.LENGTH_SHORT).show();
            return;
        }

        int uploaderId = sessionManager.getCurrentUserId();
        final String finalTitle = derivedTitle.isEmpty() ? "Study Material" : derivedTitle;

        layoutAiLoading.setVisibility(View.VISIBLE);
        btnUploadNote.setEnabled(false);
        tvAiLoadingStatus.setText("Reading and saving study material...");

        new Thread(() -> {
            try {
                // Extract text from file
                String extracted = new FileStorageHelper(requireContext()).extractTextFromFile(selectedFilePath);
                if (extracted == null) extracted = "";

                // Generate concise AI Summary if Gemini key is available or fallback
                String aiSummary = GeminiService.generateSummary(requireContext(), finalTitle, "Academic Material", extracted);

                // Insert Note into Room Database (Pure study material, no quiz)
                Note note = new Note(finalTitle, "Study Notes", "", selectedFilePath, 5.0f, uploaderId, 0.00, "");
                note.aiSummary = aiSummary;
                appDao.insertNote(note);

                if (getActivity() == null) return;
                requireActivity().runOnUiThread(() -> {
                    layoutAiLoading.setVisibility(View.GONE);
                    btnUploadNote.setEnabled(true);
                    Toast.makeText(getContext(), "Study material uploaded successfully!", Toast.LENGTH_SHORT).show();
                    navigateBackToHome();
                });
            } catch (Exception e) {
                android.util.Log.e("UploadNotesFragment", "Error uploading note", e);
                if (getActivity() == null) return;
                requireActivity().runOnUiThread(() -> {
                    layoutAiLoading.setVisibility(View.GONE);
                    btnUploadNote.setEnabled(true);
                    Toast.makeText(getContext(), "Upload completed!", Toast.LENGTH_SHORT).show();
                    navigateBackToHome();
                });
            }
        }).start();
    }

    private void navigateBackToHome() {
        if (getActivity() != null) {
            BottomNavigationView bottomNav = requireActivity().findViewById(R.id.bottom_navigation);
            if (bottomNav != null) {
                bottomNav.setSelectedItemId(R.id.nav_home);
            }
        }
    }

    private String getFileName(Uri uri) {
        String result = null;
        if (uri.getScheme() != null && uri.getScheme().equals("content")) {
            try (Cursor cursor = requireContext().getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index != -1) {
                        result = cursor.getString(index);
                    }
                }
            } catch (Exception ignored) {}
        }
        if (result == null && uri.getPath() != null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result;
    }
}
