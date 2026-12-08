package com.example.petregistry.service;

import com.example.petregistry.model.ProviderComment;
import com.example.petregistry.repo.Repositories;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Moderation of the public comments on caretakers and companies (requirement 13). Only the administrator.
 * "Hide" keeps the replies (the text is replaced by "removed"). "Delete" removes the comment and all replies below it.
 * Database only.
 */
public class CommentModerationService {

    /** One line of the screen: the comment and how deep it is in its thread (0 = a top comment). */
    public record Row(ProviderComment comment, int depth) {
    }

    /** Every comment, grouped by profile, each thread in reading order (a comment, then its replies below it). */
    public List<Row> findAll() {
        requireAdmin();
        List<ProviderComment> all = Repositories.comments().findAll();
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

    private static void requireAdmin() {
        if (!CurrentUser.isAdmin()) {
            throw new BusinessRuleException("Komentarus gali tvarkyti tik administratorius");
        }
    }
}
