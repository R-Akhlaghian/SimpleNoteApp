package com.example.simplenoteandroid;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class NotesAdapter extends RecyclerView.Adapter<NotesAdapter.NoteViewHolder> {

    private List<Note> notes;
    private OnNoteClickListener clickListener;
    private int[] cardColors = {
            0xFFFFF9C4, // Light Yellow
            0xFFE1F5FE, // Light Blue
            0xFFF3E5F5, // Light Purple
            0xFFE8F5E8, // Light Green
            0xFFFCE4EC, // Light Pink
            0xFFFFF3E0  // Light Orange
    };

    public interface OnNoteClickListener {
        void onNoteClick(Note note);
    }

    public NotesAdapter(List<Note> notes, OnNoteClickListener clickListener) {
        this.notes = notes;
        this.clickListener = clickListener;
    }

    @Override
    public NoteViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_note, parent, false);
        return new NoteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(NoteViewHolder holder, int position) {
        Note note = notes.get(position);
        holder.bind(note);

        // Set random background color
        int colorIndex = position % cardColors.length;
        holder.itemView.setBackgroundColor(cardColors[colorIndex]);
    }

    @Override
    public int getItemCount() {
        return notes.size();
    }

    public class NoteViewHolder extends RecyclerView.ViewHolder {
        private TextView tvNoteTitle;
        private TextView tvNoteDescription;
        private TextView tvCreatorName;
        private TextView tvCreatedDate;

        public NoteViewHolder(View itemView) {
            super(itemView);
            tvNoteTitle = itemView.findViewById(R.id.tv_note_title);
            tvNoteDescription = itemView.findViewById(R.id.tv_note_description);
            tvCreatorName = itemView.findViewById(R.id.tv_creator_name);
            tvCreatedDate = itemView.findViewById(R.id.tv_created_date);

            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (position != RecyclerView.NO_POSITION && clickListener != null) {
                    clickListener.onNoteClick(notes.get(position));
                }
            });
        }

        public void bind(Note note) {
            tvNoteTitle.setText(note.getTitle());
            tvNoteDescription.setText(note.getDescription());
            tvCreatorName.setText(note.getCreatorName());
            tvCreatedDate.setText(note.getTimeAgo());
        }
    }
}
