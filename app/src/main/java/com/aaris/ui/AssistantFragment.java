package com.aaris.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aaris.R;
import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.core.Services;
import com.aaris.data.entity.AssistantMessage;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

/** Offline agricultural assistant chat (M19). History is stored locally per user. */
public class AssistantFragment extends Fragment {
    private final List<AssistantMessage> messages = new ArrayList<>();
    private RecyclerView list;
    private ChatAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        View v = inflater.inflate(R.layout.fragment_assistant, container, false);
        list = v.findViewById(R.id.messages);
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        list.setLayoutManager(lm);
        adapter = new ChatAdapter();
        list.setAdapter(adapter);
        TextInputEditText input = v.findViewById(R.id.input);
        v.findViewById(R.id.send).setOnClickListener(x -> {
            String q = input.getText() == null ? "" : input.getText().toString().trim();
            if (q.isEmpty()) {
                return;
            }
            input.setText("");
            AssistantMessage pending = new AssistantMessage();
            pending.role = "user";
            pending.text = q;
            messages.add(pending);
            adapter.notifyItemInserted(messages.size() - 1);
            list.scrollToPosition(messages.size() - 1);
            Async.call(() -> Services.get().assistant.ask(q), r -> {
                if (!isAdded()) {
                    return;
                }
                if (r.isOk()) {
                    messages.add(r.data);
                    adapter.notifyItemInserted(messages.size() - 1);
                    list.scrollToPosition(messages.size() - 1);
                } else {
                    Toast.makeText(requireContext(), I18n.t(r.error), Toast.LENGTH_LONG).show();
                }
            });
        });
        return v;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // The host activities draw their own header and have no options menu, so "Clear history" is a button.
        MaterialButton clear = new MaterialButton(requireContext(), null,
                com.google.android.material.R.attr.borderlessButtonStyle);
        clear.setText(I18n.t("Clear history"));
        clear.setOnClickListener(x -> Async.call(() -> {
            Services.get().assistant.clearHistory();
            return Result.ok(Boolean.TRUE);
        }, r -> load()));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.END;
        ((LinearLayout) view).addView(clear, 0, lp);
        load();
    }

    private void load() {
        Async.call(() -> Result.ok(Services.get().assistant.history()), r -> {
            if (!isAdded() || !r.isOk()) {
                return;
            }
            messages.clear();
            if (r.data.isEmpty()) {
                AssistantMessage welcome = new AssistantMessage();
                welcome.role = "assistant";
                // Chat text is selectable (styled), which the on-screen translator skips: translate here.
                welcome.text = I18n.t("Hello. I answer from the knowledge base and records stored on this phone, without internet. "
                        + "Ask about a crop (\"tomato spacing\", \"potato soil pH\"), describe symptoms "
                        + "(\"orange pustules on wheat leaves\"), or ask about your fields and the last AI prediction.");
                messages.add(welcome);
            }
            messages.addAll(r.data);
            adapter.notifyDataSetChanged();
            list.scrollToPosition(Math.max(0, messages.size() - 1));
        });
    }

    private final class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new RecyclerView.ViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat, parent, false)) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int position) {
            AssistantMessage m = messages.get(position);
            boolean user = "user".equals(m.role);
            MaterialCardView bubble = h.itemView.findViewById(R.id.bubble);
            TextView text = h.itemView.findViewById(R.id.text);
            text.setText(m.text);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bubble.getLayoutParams();
            lp.gravity = user ? Gravity.END : Gravity.START;
            bubble.setLayoutParams(lp);
            bubble.setCardBackgroundColor(Ui.attr(requireContext(), user
                    ? com.google.android.material.R.attr.colorPrimaryContainer
                    : com.google.android.material.R.attr.colorSurfaceVariant));
        }

        @Override
        public int getItemCount() {
            return messages.size();
        }
    }
}
