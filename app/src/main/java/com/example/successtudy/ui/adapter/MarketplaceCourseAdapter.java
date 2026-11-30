package com.example.successtudy.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.successtudy.R;
import com.example.successtudy.database.entity.Note;

import java.util.List;

public class MarketplaceCourseAdapter extends RecyclerView.Adapter<MarketplaceCourseAdapter.CourseViewHolder> {

    public interface OnSummaryClickListener {
        void onSummaryClick(Note note, Button button);
    }

    private final List<Note> courseList;
    private final OnSummaryClickListener listener;

    public MarketplaceCourseAdapter(List<Note> courseList, OnSummaryClickListener listener) {
        this.courseList = courseList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public CourseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_marketplace_course, parent, false);
        return new CourseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CourseViewHolder holder, int position) {
        Note note = courseList.get(position);
        holder.tvCourseName.setText(note.title);

        holder.btnSummary.setOnClickListener(v -> {
            if (listener != null) {
                listener.onSummaryClick(note, holder.btnSummary);
            }
        });
    }

    @Override
    public int getItemCount() {
        return courseList != null ? courseList.size() : 0;
    }

    static class CourseViewHolder extends RecyclerView.ViewHolder {
        TextView tvCourseName;
        Button btnSummary;

        public CourseViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCourseName = itemView.findViewById(R.id.tvMarketplaceCourseName);
            btnSummary = itemView.findViewById(R.id.btnCourseSummary);
        }
    }
}
