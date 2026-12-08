package com.example.petregistry.service;

import com.example.petregistry.model.ProviderComment;
import com.example.petregistry.repo.Repositories;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The public comments on caretakers and companies (requirement 13), on the desktop.
 * Administrator: sees every comment, answers, and moderates. "Hide" keeps the replies (the text is replaced by
 * "removed"). "Delete" removes the comment and all replies below it.
 * Company manager: he is the service provider, so he sees the comments on his company's profile and on the
 * profiles of its caretakers, and answers them.
 * Anybody edits only his own comments (the same rules as the REST API). Database only.
 */
public class CommentModerationService {

    private static final int MAX_LENGTH = 2000;     // the same limit as the REST API

    /** One line of the screen: the comment and how deep it is in its thread (0 = a top comment). */
    public record Row(ProviderComment comment, int depth) {
    }

    /**
     * The comments the user may see, grouped by profile, each thread in reading order
     * (a comment, then its replies below it). A manager gets only his company's profiles.
     */
    public List<Row> findAll() {
        requireLoggedIn();
        List<ProviderComment> all = Repositories.comments().findAll().stream()
                .filter(CommentModerationService::inScope)
                .toList();
        Map<Integer, List<ProviderComment>> replies = new HashMap<>();
        List<ProviderComment> tops = new ArrayList<>();
        for (ProviderComment comment : all) {
            if (comment.getParent() == null) {
                tops.add(comment);
            } else {
                replies.computeIfAbsent(comment.getParent().getId(), k -> new ArrayList<>()).add(comment);
            }
        }
        tops.sort(Comparator.comparing(CommentModerationService::profileName).thenComparing(ProviderComment::getId));
        // Depth-first walk with an explicit stack (no recursion: a very deep thread cannot overflow the call stack).
        List<Row> rows = new ArrayList<>();
        for (ProviderComment top : tops) {
            List<Row> stack = new ArrayList<>(List.of(new Row(top, 0)));
            while (!stack.isEmpty()) {
                Row row = stack.remove(stack.size() - 1);
                rows.add(row);
                List<ProviderComment> children = replies.getOrDefault(row.comment().getId(), List.of());
                for (int i = children.size() - 1; i >= 0; i--) {     // reversed, so the oldest reply comes out first
                    stack.add(new Row(children.get(i), row.depth() + 1));
                }
            }
        }
        return rows;
    }

    /** The profile the comment is written on, for the table. */
    public static String profileName(ProviderComment comment) {
        if (comment.getCaretaker() != null) {
            return "Prižiūrėtojas: " + comment.getCaretaker().getFullName();
        }
        return comment.getCompany() == null ? "" : "Įmonė: " + comment.getCompany().getName();
    }

    /** Writes an answer to the comment. It goes on the same profile, one level deeper. */
    public ProviderComment reply(ProviderComment parent, String body) {
        requireLoggedIn();
        if (!inScope(parent)) {
            throw new BusinessRuleException("Galite atsakyti tik į savo įmonės profilių komentarus");
        }
        if (parent.isRemoved()) {
            throw new BusinessRuleException("Į pašalintą komentarą atsakyti negalima");
        }
        ProviderComment answer = new ProviderComment();
        answer.answer(parent);
        answer.setAuthor(CurrentUser.get());
        answer.setBody(checkBody(body));
        return Repositories.comments().create(answer);
    }

    /** Changes the text of the user's OWN comment and marks it as edited. */
    public void edit(ProviderComment comment, String body) {
        requireLoggedIn();
        if (comment.getAuthor() == null || comment.getAuthor().getId() != CurrentUser.get().getId()) {
            throw new BusinessRuleException("Redaguoti galima tik savo komentarą");
        }
        if (comment.isRemoved()) {
            throw new BusinessRuleException("Pašalinto komentaro redaguoti negalima");
        }
        comment.setBody(checkBody(body));
        comment.setEditedAt(LocalDateTime.now());
        Repositories.comments().update(comment);
    }

    public void hide(ProviderComment comment) {
        requireAdmin();
        Repositories.comments().setRemoved(comment.getId(), true);
    }

    public void restore(ProviderComment comment) {
        requireAdmin();
        Repositories.comments().setRemoved(comment.getId(), false);
    }

    public void deleteWithReplies(ProviderComment comment) {
        requireAdmin();
        Repositories.comments().deleteBranch(comment.getId());
    }

    /** Is the comment on a profile the user may see? Admin: all. Manager: his company or its caretakers. */
    private static boolean inScope(ProviderComment comment) {
        Integer own = CurrentUser.scopeCompanyId();
        if (own == null) {
            return CurrentUser.isAdmin();
        }
        if (comment.getCompany() != null) {
            return comment.getCompany().getId() == own;
        }
        return comment.getCaretaker() != null && comment.getCaretaker().getCompany() != null
                && comment.getCaretaker().getCompany().getId() == own;
    }

    private static String checkBody(String body) {
        if (body == null || body.isBlank()) {
            throw new BusinessRuleException("Komentaras negali būti tuščias");
        }
        if (body.trim().length() > MAX_LENGTH) {
            throw new BusinessRuleException("Komentaras per ilgas (daugiausia " + MAX_LENGTH + " simbolių)");
        }
        return body.trim();
    }

    private static void requireLoggedIn() {
        if (CurrentUser.get() == null) {
            throw new BusinessRuleException("Pirmiausia prisijunkite");
        }
    }

    private static void requireAdmin() {
        if (!CurrentUser.isAdmin()) {
            throw new BusinessRuleException("Komentarus slėpti ir šalinti gali tik administratorius");
        }
    }
}
