package com.example.petregistry.android.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentProviderBinding;
import com.example.petregistry.android.databinding.ItemCommentBinding;
import com.example.petregistry.android.model.Dto;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * The public profile of a caretaker, a company, or (reviews only) a pet owner:
 * average rating, reviews, and the PUBLIC COMMENTS with replies (requirement 13).
 * <p>
 * The server sends the comments as a TREE: each comment has a "replies" list that holds more comments,
 * and so on, with no depth limit. We draw the tree with a recursive method: draw(comment, depth) adds the
 * comment, then calls draw(reply, depth + 1) for each reply, and the depth makes the left indentation.
 * An administrator can remove a comment: then body is null and "removed" is true, but the replies stay.
 */
public class ProviderProfileFragment extends BaseFragment {

    private static final String ARG_KIND = "kind";
    private static final String ARG_ID = "id";
    private static final String ARG_NAME = "name";

    enum Kind { CARETAKER, COMPANY, OWNER }

    private FragmentProviderBinding b;
    private Kind kind;
    private int id;
    private String name;

    public static ProviderProfileFragment forCaretaker(int id, String name) {
        return create(Kind.CARETAKER, id, name);
    }

    public static ProviderProfileFragment forCompany(int id, String name) {
        return create(Kind.COMPANY, id, name);
    }

    public static ProviderProfileFragment forOwner(int id, String name) {
        return create(Kind.OWNER, id, name);
    }

    private static ProviderProfileFragment create(Kind kind, int id, String name) {
        ProviderProfileFragment f = new ProviderProfileFragment();
        Bundle args = new Bundle();
        args.putString(ARG_KIND, kind.name());
        args.putInt(ARG_ID, id);
        args.putString(ARG_NAME, name);
        f.setArguments(args);
        return f;
    }

    @Override
    protected String screenTitle() {
        return name == null ? getString(R.string.pp_title) : name;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Bundle args = requireArguments();
        kind = Kind.valueOf(args.getString(ARG_KIND));
        id = args.getInt(ARG_ID);
        name = args.getString(ARG_NAME);
        b = FragmentProviderBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        b.name.setText(name);
        b.commentsBox.setVisibility(kind == Kind.OWNER ? View.GONE : View.VISIBLE);
        b.addComment.setOnClickListener(v -> writeComment(null));
    }

    @Override
    public void onResume() {
        super.onResume();
        loadHeader();
        loadReviews();
        if (kind != Kind.OWNER) {
            loadComments();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // header and reviews
    // ---------------------------------------------------------------------------------------------

    private void loadHeader() {
        Context c = requireContext();
        if (kind == Kind.CARETAKER) {
            load(api().caretaker(id), t -> {
                b.name.setText(t.fullName());
                b.rating.setText(Fmt.rating(c, t.averageRating));
                StringBuilder info = new StringBuilder();
                if (t.experienceYears != null) {
                    info.append(c.getString(R.string.pp_experience, t.experienceYears)).append('\n');
                }
                if (t.companyName != null) {
                    info.append(c.getString(R.string.pp_company, t.companyName)).append('\n');
                } else {
                    info.append(c.getString(R.string.pp_independent)).append('\n');
                }
                if (t.bio != null && !t.bio.isEmpty()) {
                    info.append(t.bio).append('\n');
                }
                // contact data is null for most users: the server only sends it to the person and his manager
                if (t.phone != null) {
                    info.append(t.phone).append('\n');
                }
                if (t.email != null) {
                    info.append(t.email);
                }
                b.info.setText(info.toString().trim());
            });
        } else if (kind == Kind.COMPANY) {
            load(api().company(id), co -> {
                b.name.setText(co.name);
                // the same rating as in the service search: the company and its caretakers together
                b.rating.setText(Fmt.rating(c, co.providerRating));
                b.info.setText(c.getString(R.string.pp_company_info, co.city, co.address,
                        co.servicesCount, co.caretakersCount));
            });
        } else {
            b.info.setText(R.string.pp_owner_info);
        }
    }

    private void loadReviews() {
        Call<List<Dto.Review>> call = kind == Kind.COMPANY ? api().reviews(null, id) : api().reviews(id, null);
        load(call, reviews -> {
            Context c = requireContext();
            List<RowAdapter.Row> rows = new ArrayList<>();
            double sum = 0;
            for (Dto.Review r : reviews) {
                sum += r.rating;
                rows.add(new RowAdapter.Row(r, Fmt.stars(r.rating) + "  " + r.authorName)
                        .subtitle(r.comment == null ? "" : r.comment)
                        .meta(Fmt.dateTime(r.createdAt)));
            }
            if (kind == Kind.OWNER) {
                b.rating.setText(reviews.isEmpty() ? c.getString(R.string.no_rating) : Fmt.rating(c, sum / reviews.size()));
            }
            b.noReviews.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
            RowViews.fill(b.reviews, rows, null, null);
        });
    }

    // ---------------------------------------------------------------------------------------------
    // the comment tree
    // ---------------------------------------------------------------------------------------------

    private void loadComments() {
        Call<List<Dto.Comment>> call = kind == Kind.COMPANY ? api().companyComments(id) : api().caretakerComments(id);
        load(call, comments -> {
            b.comments.removeAllViews();
            b.noComments.setVisibility(comments.isEmpty() ? View.VISIBLE : View.GONE);
            for (Dto.Comment comment : comments) {
                draw(comment, 0);
            }
        });
    }

    /** Adds one comment, then all its replies one level deeper. */
    private void draw(Dto.Comment comment, int depth) {
        Context c = requireContext();
        ItemCommentBinding v = ItemCommentBinding.inflate(LayoutInflater.from(c), b.comments, false);
        float dp = c.getResources().getDisplayMetrics().density;
        int indent = (int) (Math.min(depth, 6) * 14 * dp);
        v.commentRoot.setPadding(indent, v.commentRoot.getPaddingTop(), 0, v.commentRoot.getPaddingBottom());

        if (comment.removed) {
            v.author.setText(R.string.cm_removed_author);
            v.body.setText(R.string.cm_removed);
            v.body.setTypeface(null, Typeface.ITALIC);
            v.editButton.setVisibility(View.GONE);
        } else {
            v.author.setText(comment.authorName + " · " + Labels.role(c, comment.authorRole));
            v.body.setText(comment.body);
            v.body.setTypeface(null, Typeface.NORMAL);
            v.editButton.setVisibility(comment.mine ? View.VISIBLE : View.GONE);
        }
        v.time.setText(Fmt.dateTime(comment.createdAt)
                + (comment.edited ? " · " + getString(R.string.chat_edited) : ""));
        v.replyButton.setOnClickListener(x -> writeComment(comment));
        v.editButton.setOnClickListener(x -> editComment(comment));
        b.comments.addView(v.getRoot());

        if (comment.replies != null) {
            for (Dto.Comment reply : comment.replies) {
                draw(reply, depth + 1);
            }
        }
    }

    /** parent == null: a new top comment; otherwise an answer to "parent". */
    private void writeComment(@Nullable Dto.Comment parent) {
        EditText input = new EditText(requireContext());
        input.setHint(parent == null ? R.string.cm_hint : R.string.cm_reply_hint);
        input.setMinLines(3);
        input.setGravity(android.view.Gravity.TOP);
        dialog()
                .setTitle(parent == null ? R.string.cm_write : R.string.cm_reply)
                .setView(wrap(input))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.send, (d, w) -> {
                    Dto.CommentRequest body = new Dto.CommentRequest(input.getText().toString().trim(),
                            parent == null ? null : parent.id);
                    Call<Dto.Comment> call = kind == Kind.COMPANY ? api().addCompanyComment(id, body)
                            : api().addCaretakerComment(id, body);
                    load(call, created -> {
                        snack(R.string.cm_sent);
                        loadComments();
                    });
                })
                .show();
    }

    private void editComment(Dto.Comment comment) {
        EditText input = new EditText(requireContext());
        input.setText(comment.body);
        dialog()
                .setTitle(R.string.edit)
                .setView(wrap(input))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) ->
                        load(api().editComment(comment.id, new Dto.EditBodyRequest(input.getText().toString().trim())),
                                updated -> loadComments()))
                .show();
    }

    private View wrap(EditText input) {
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        FrameLayout box = new FrameLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        return box;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
