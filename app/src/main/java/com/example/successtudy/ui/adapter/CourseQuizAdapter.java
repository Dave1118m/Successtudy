package com.example.successtudy.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.successtudy.R;
import com.example.successtudy.database.entity.Note;

import java.util.List;

public class CourseQuizAdapter extends RecyclerView.Adapter<CourseQuizAdapter.CourseViewHolder> {

    public interface OnCourseActionListener {
        void onCourseSelected(Note note);
        void onCourseDeleted(Note note);
    }

    private final List<Note> courseList;
    private final OnCourseActionListener listener;

    public CourseQuizAdapter(List<Note> courseList, OnCourseActionListener listener) {
        this.courseList = courseList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public CourseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quiz_course, parent, false);
        return new CourseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CourseViewHolder holder, int position) {
        Note note = courseList.get(position);
        holder.tvCourseTitle.setText(note.title);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onCourseSelected(note);
        });

        holder.btnDeleteCourseCard.setOnClickListener(v -> {
            if (listener != null) listener.onCourseDeleted(note);
        });
    }

    @Override
    public int getItemCount() {
        return courseList != null ? courseList.size() : 0;
    }

    static class CourseViewHolder extends RecyclerView.ViewHolder {
        TextView tvCourseTitle;
        TextView tvCourseSubtitle;
        ImageButton btnDeleteCourseCard;

        public CourseViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCourseTitle = itemView.findViewById(R.id.tvCourseTitle);
            tvCourseSubtitle = itemView.findViewById(R.id.tvCourseSubtitle);
            btnDeleteCourseCard = itemView.findViewById(R.id.btnDeleteCourseCard);
        }
    }
}
