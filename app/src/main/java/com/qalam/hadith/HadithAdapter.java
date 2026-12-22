package com.qalam.hadith;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class HadithAdapter extends RecyclerView.Adapter<HadithAdapter.VH> {

    public interface OnItemClick {
        void onClick(Hadith hadith);
    }

    public interface OnFiltered {
        void onFiltered(int count);
    }

    private final List<Hadith> all;
    private final List<Hadith> shown = new ArrayList<>();
    private final OnItemClick clickListener;
    private OnFiltered filteredListener;
    private int activeNumber = -1;
    private boolean playing;

    public HadithAdapter(List<Hadith> data, OnItemClick clickListener) {
        this.all = data;
        this.shown.addAll(data);
        this.clickListener = clickListener;
    }

    public void setOnFiltered(OnFiltered listener) {
        this.filteredListener = listener;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void filter(String query) {
        String q = ArabicText.normalize(query);
        shown.clear();
        if (q.isEmpty()) {
            shown.addAll(all);
        } else if (ArabicText.isNumber(q)) {
            for (Hadith h : all) {
                if (String.valueOf(h.number).equals(q)) shown.add(h);
            }
        } else {
            for (Hadith h : all) {
                if (h.searchKey.contains(q)) shown.add(h);
            }
        }
        notifyDataSetChanged();
        if (filteredListener != null) filteredListener.onFiltered(shown.size());
    }

    public void setActive(int number, boolean isPlaying) {
        if (number == activeNumber && isPlaying == playing) return;
        int old = activeNumber;
        activeNumber = number;
        playing = isPlaying;
        notifyNumber(old);
        notifyNumber(number);
    }

    public int positionOf(int number) {
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).number == number) return i;
        }
        return -1;
    }

    private void notifyNumber(int number) {
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).number == number) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_hadith, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Hadith h = shown.get(position);
        holder.number.setText(String.valueOf(h.number));
        holder.title.setText(h.title);
        holder.narrator.setText(h.narrator);
        boolean active = h.number == activeNumber;
        holder.itemView.setActivated(active);
        holder.indicator.setVisibility(active ? View.VISIBLE : View.GONE);
        holder.indicator.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        boolean showText = active && !h.text.isEmpty();
        holder.text.setText(h.text);
        holder.text.setVisibility(showText ? View.VISIBLE : View.GONE);
        holder.divider.setVisibility(showText ? View.VISIBLE : View.GONE);
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }

    class VH extends RecyclerView.ViewHolder {
        final TextView number;
        final TextView title;
        final TextView narrator;
        final ImageView indicator;
        final TextView text;
        final View divider;

        VH(@NonNull View itemView) {
            super(itemView);
            number = itemView.findViewById(R.id.item_number);
            title = itemView.findViewById(R.id.item_title);
            narrator = itemView.findViewById(R.id.item_narrator);
            indicator = itemView.findViewById(R.id.item_indicator);
            text = itemView.findViewById(R.id.item_text);
            divider = itemView.findViewById(R.id.item_divider);
            text.setTypeface(FontProvider.reading(itemView.getContext()));
            PressEffect.apply(itemView, 0.97f);
            itemView.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && clickListener != null) {
                    clickListener.onClick(shown.get(pos));
                }
            });
        }
    }
}
