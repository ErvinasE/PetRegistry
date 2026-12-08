package com.example.petregistry.android.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentReviewFormBinding;
import com.example.petregistry.android.model.Dto;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Write a review after a COMPLETED reservation (requirement 12): stars 1-5 and a comment.
 * The targets come from GET /api/reservations/{id}/review-targets (who the author may review: an owner reviews the
 * caretaker and the company, a caretaker reviews the owner). The server allows one review per target and person.
 * A caretaker also rates the pet's behaviour.
 */
public class ReviewFormFragment extends BaseFragment {

    private static final String ARG_ID = "id";

    private FragmentReviewFormBinding b;
    private int reservationId;
    private Choice<Dto.ReviewTarget> targetChoice;
    private final Map<String, TextInputLayout> inputs = new LinkedHashMap<>();

    public static ReviewFormFragment create(int reservationId) {
        ReviewFormFragment f = new ReviewFormFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_ID, reservationId);
        f.setArguments(args);
        return f;
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.review_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        reservationId = requireArguments().getInt(ARG_ID);
        b = FragmentReviewFormBinding.inflate(inflater, container, false);
        inputs.put("rating", b.targetLayout);
        inputs.put("comment", b.commentLayout);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        boolean caretaker = backend().session().role() == Dto.Role.CARETAKER;
        b.behaviorBox.setVisibility(caretaker ? View.VISIBLE : View.GONE);
        targetChoice = new Choice<>(requireContext(), b.target);
        // the server lists everybody I may review; I may review each one only once, so remove the done ones
        load(api().reservationReviews(reservationId), reviews ->
                load(api().reviewTargets(reservationId), targets -> {
                    List<Dto.ReviewTarget> open = remaining(targets, reviews, backend().session().userId());
                    targetChoice.set(open, t -> t.name, null);
                    if (open.size() == 1) {
                        targetChoice.select(0);
                    }
                }));
        b.sendButton.setOnClickListener(v -> send(caretaker));
    }

    /**
     * The targets the user may still review. The server allows ONE review per author per reservation
     * ("Šis autorius jau paliko atsiliepimą šiai rezervacijai"), so when the user already wrote one, nothing is left.
     */
    static List<Dto.ReviewTarget> remaining(List<Dto.ReviewTarget> targets, List<Dto.Review> reviews, int authorId) {
        for (Dto.Review r : reviews) {
            if (r.authorId != null && r.authorId == authorId) {
                return new ArrayList<>();
            }
        }
        return new ArrayList<>(targets);
    }

    private void send(boolean caretaker) {
        Dto.ReviewTarget target = targetChoice.value();
        if (target == null) {
            b.targetLayout.setError(getString(R.string.review_pick_target));
            return;
        }
        Dto.ReviewRequest body = new Dto.ReviewRequest();
        body.targetUserId = target.userId;
        body.targetCompanyId = target.companyId;
        int stars = Math.round(b.rating.getRating());
        body.rating = stars == 0 ? null : stars;
        if (caretaker) {
            int behavior = Math.round(b.behavior.getRating());
            body.petBehaviorRating = behavior == 0 ? null : behavior;
        }
        body.comment = b.comment.getText() == null ? "" : b.comment.getText().toString().trim();
        main().hideKeyboard();
        b.sendButton.setEnabled(false);
        load(api().writeReview(reservationId, body), review -> {
            snack(R.string.review_sent);
            main().pop();
        }, error -> {
            b.sendButton.setEnabled(true);
            showFieldErrors(error, inputs);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
