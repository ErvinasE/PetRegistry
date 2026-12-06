package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

// Public comments on a provider profile (requirement 13). A comment can answer another comment (parentId),
// and that answer can have answers, with no depth limit.
public final class CommentDtos {

    private CommentDtos() {
    }

    // parentId null = a new top comment
    public record CommentRequest(
            @NotBlank(message = "Komentaras negali būti tuščias")
            @Size(max = 2000, message = "Komentaras per ilgas (daugiausia 2000 simbolių)") String body,
            Integer parentId) {
    }

    public record EditCommentRequest(
            @NotBlank(message = "Komentaras negali būti tuščias")
            @Size(max = 2000, message = "Komentaras per ilgas (daugiausia 2000 simbolių)") String body) {
    }

    // removed = an administrator removed it: body and author are null, but the replies stay.
    // replies is the tree below this comment (empty in the flat list).
    public record CommentResponse(Integer id, Integer caretakerId, Integer companyId, Integer authorId,
                                  String authorName, Role authorRole, Integer parentId, String body,
                                  LocalDateTime createdAt, LocalDateTime editedAt, boolean edited,
                                  boolean removed, boolean mine, List<CommentResponse> replies) {
    }
}
