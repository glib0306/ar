package com.aaris.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.aaris.R;

import java.util.ArrayList;
import java.util.List;

/** RecyclerView adapter showing a title and subtitle per item. */
public class TwoLineAdapter<T> extends RecyclerView.Adapter<TwoLineAdapter.Holder> {
    public interface Binder<T> {
        String title(T item);

        String subtitle(T item);
    }

    public interface Click<T> {
        void onClick(T item);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView subtitle;

        Holder(View v) {
            super(v);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
        }
    }

    private final List<T> items = new ArrayList<>();
    private final Binder<T> binder;
    private final Click<T> click;
    private final Click<T> longClick;

    public TwoLineAdapter(Binder<T> binder, Click<T> click, Click<T> longClick) {
        this.binder = binder;
        this.click = click;
        this.longClick = longClick;
    }

    public void submit(List<T> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_two_line, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        T item = items.get(position);
        h.title.setText(binder.title(item));
        String sub = binder.subtitle(item);
        h.subtitle.setText(sub);
        h.subtitle.setVisibility(sub == null || sub.isEmpty() ? View.GONE : View.VISIBLE);
        h.itemView.setOnClickListener(v -> {
            if (click != null) {
                click.onClick(item);
            }
        });
        h.itemView.setOnLongClickListener(v -> {
            if (longClick != null) {
                longClick.onClick(item);
                return true;
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
