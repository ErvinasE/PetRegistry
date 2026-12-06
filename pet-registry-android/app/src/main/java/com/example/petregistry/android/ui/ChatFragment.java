package com.example.petregistry.android.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentChatBinding;
import com.example.petregistry.android.databinding.ItemMessageBinding;
import com.example.petregistry.android.model.Dto;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Chat of one reservation (requirement 10).
 * <p>
 * The server has no push (no way to tell the phone "a message arrived"), so while this screen is open the app
 * asks every 4 seconds (polling): GET /api/reservations/{id}/messages. It is like setInterval + fetch in a web page.
 * Messages that were unread when they first arrived stay highlighted while the screen is open, although the app
 * marks them as read at once (PATCH .../messages/read), so the red numbers in the lists go away.
 */
public class ChatFragment extends BaseFragment {

    private static final String ARG_ID = "id";
    private static final long POLL_MS = 4000;

    private FragmentChatBinding b;
    private int reservationId;
    private Choice<Dto.Participant> recipient;
    private final List<Dto.Message> messages = new ArrayList<>();
    private final Set<Integer> highlighted = new HashSet<>();
    private MessageAdapter adapter;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            fetch();
            handler.postDelayed(this, POLL_MS);
        }
    };

    public static ChatFragment create(int reservationId) {
        ChatFragment f = new ChatFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_ID, reservationId);
        f.setArguments(args);
        return f;
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.chat_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        reservationId = requireArguments().getInt(ARG_ID);
        b = FragmentChatBinding.inflate(inflater, container, false);
        adapter = new MessageAdapter();
        LinearLayoutManager manager = new LinearLayoutManager(requireContext());
        manager.setStackFromEnd(true);
        b.messages.setLayoutManager(manager);
        b.messages.setAdapter(adapter);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        recipient = new Choice<>(requireContext(), b.recipient);
        recipient.set(new ArrayList<>(), p -> p.name, getString(R.string.chat_everyone));
        load(api().participants(reservationId), list -> {
            // do not offer myself as a recipient
            List<Dto.Participant> others = new ArrayList<>();
            for (Dto.Participant p : list) {
                if (p.id != backend().session().userId()) {
                    others.add(p);
                }
            }
            recipient.set(others, p -> p.name + " (" + Labels.role(requireContext(), p.role) + ")",
                    getString(R.string.chat_everyone));
        }, error -> { });
        b.sendButton.setOnClickListener(v -> send());
    }

    @Override
    public void onResume() {
        super.onResume();
        handler.post(poll);
    }

    @Override
    public void onPause() {
        handler.removeCallbacks(poll);
        super.onPause();
    }

    private void fetch() {
        if (!alive()) {
            return;
        }
        load(api().messages(reservationId), list -> {
            boolean newUnread = false;
            for (Dto.Message m : list) {
                if (m.unread) {
                    highlighted.add(m.id);
                    newUnread = true;
                }
            }
            boolean changed = changed(list);
            if (changed) {
                // stay at the end of the chat if the user is already there (or this is the first load)
                boolean follow = messages.isEmpty() || !b.messages.canScrollVertically(1);
                messages.clear();
                messages.addAll(list);
                adapter.notifyDataSetChanged();
                if (follow) {
                    b.messages.scrollToPosition(Math.max(0, messages.size() - 1));
                }
            }
            b.empty.setVisibility(messages.isEmpty() ? View.VISIBLE : View.GONE);
            if (newUnread) {
                markRead();
            }
        }, error -> {
            // a failed poll is not worth a message every 4 seconds
        });
    }

    private boolean changed(List<Dto.Message> list) {
        if (list.size() != messages.size()) {
            return true;
        }
        for (int i = 0; i < list.size(); i++) {
            Dto.Message a = list.get(i);
            Dto.Message o = messages.get(i);
            if (!a.id.equals(o.id) || a.edited != o.edited || a.unread != o.unread || !a.body.equals(o.body)) {
                return true;
            }
        }
        return false;
    }

    private void markRead() {
        load(api().markRead(reservationId), result -> main().refreshUnread(), error -> { });
    }

    private void send() {
        String text = b.input.getText() == null ? "" : b.input.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        Dto.Participant to = recipient.value();
        b.sendButton.setEnabled(false);
        load(api().sendMessage(reservationId, new Dto.MessageRequest(text, to == null ? null : to.id)), m -> {
            b.sendButton.setEnabled(true);
            b.input.setText("");
            b.inputLayout.setError(null);
            fetch();
        }, error -> {
            b.sendButton.setEnabled(true);
            if (!error.fields.isEmpty() && error.fields.containsKey("body")) {
                b.inputLayout.setError(error.fields.get("body"));
            } else {
                showError(error);
            }
        });
    }

    /** Own message: edit or delete. */
    private void ownMessageMenu(Dto.Message m) {
        dialog()
                .setItems(new CharSequence[]{getString(R.string.edit), getString(R.string.delete)}, (d, which) -> {
                    if (which == 0) {
                        editMessage(m);
                    } else {
                        confirmDelete(() -> load(api().deleteMessage(m.id), v -> fetch()));
                    }
                })
                .show();
    }

    private void editMessage(Dto.Message m) {
        EditText input = new EditText(requireContext());
        input.setText(m.body);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        FrameLayout box = new FrameLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        dialog()
                .setTitle(R.string.edit)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) ->
                        load(api().editMessage(m.id, new Dto.EditBodyRequest(input.getText().toString().trim())),
                                x -> fetch()))
                .show();
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(poll);
        super.onDestroyView();
        b = null;
    }

    // ---------------------------------------------------------------------------------------------

    private class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemMessageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Dto.Message m = messages.get(position);
            ItemMessageBinding v = holder.v;
            boolean unread = highlighted.contains(m.id);
            String who = m.mine ? getString(R.string.chat_me) : m.senderName;
            if (m.recipientName != null) {
                who = who + " → " + m.recipientName;
            }
            v.sender.setText(who);
            v.body.setText(m.body);
            String time = Fmt.dateTime(m.sentAt) + (m.edited ? " · " + getString(R.string.chat_edited) : "");
            v.time.setText(time);
            v.body.setTypeface(null, unread ? Typeface.BOLD : Typeface.NORMAL);

            int color = unread ? R.color.bubble_unread : m.mine ? R.color.bubble_mine : R.color.bubble_other;
            v.bubble.getBackground().mutate().setTint(requireContext().getColor(color));
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.bubble.getLayoutParams();
            lp.gravity = m.mine ? Gravity.END : Gravity.START;
            v.bubble.setLayoutParams(lp);

            if (m.mine) {
                v.bubble.setOnLongClickListener(x -> {
                    ownMessageMenu(m);
                    return true;
                });
            } else {
                v.bubble.setOnLongClickListener(null);
                v.bubble.setLongClickable(false);
            }
        }

        @Override
        public int getItemCount() {
            return messages.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ItemMessageBinding v;

            Holder(ItemMessageBinding v) {
                super(v.getRoot());
                this.v = v;
            }
        }
    }
}
