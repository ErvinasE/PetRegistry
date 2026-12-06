package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CommentDtos.CommentRequest;
import com.example.petregistryapi.dto.CommentDtos.CommentResponse;
import com.example.petregistryapi.entity.ProviderComment;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CaretakerRepository;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.ProviderCommentRepository;
import com.example.petregistryapi.repository.UserRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

// Public questions and comments on the profile of a caretaker or a company (requirement 13).
//   Everybody who is logged in reads, writes and answers (an answer can be answered again, with no depth limit).
//   Only the author changes his comment. Only an administrator removes a comment.
//   "Remove" hides the text but keeps the answers (so the conversation below does not disappear);
//   "hard" delete removes the comment and everything below it.
@Service
@Transactional(readOnly = true)
public class CommentService {

    private final ProviderCommentRepository commentRepository;
    private final CaretakerRepository caretakerRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    public CommentService(ProviderCommentRepository commentRepository, CaretakerRepository caretakerRepository,
                          CompanyRepository companyRepository, UserRepository userRepository) {
        this.commentRepository = commentRepository;
        this.caretakerRepository = caretakerRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
    }

    // Which profile: a caretaker's or a company's
    public enum Profile {
        CARETAKER, COMPANY
    }

    // flat = false: a tree (top comments, each with its "replies"). flat = true: one list, oldest first.
    public List<CommentResponse> list(AuthUser actor, Profile profile, int profileId, boolean flat) {
        checkProfile(profile, profileId);
        List<ProviderComment> all = profile == Profile.CARETAKER
                ? commentRepository.findByCaretakerIdOrderByCreatedAtAscIdAsc(profileId)
                : commentRepository.findByCompanyIdOrderByCreatedAtAscIdAsc(profileId);
        return flat ? all.stream().map(c -> toResponse(c, actor, List.of())).toList() : toTree(all, actor);
    }

    @Transactional
    public CommentResponse create(AuthUser actor, Profile profile, int profileId, CommentRequest request) {
        checkProfile(profile, profileId);
        ProviderComment comment = new ProviderComment();
        if (profile == Profile.CARETAKER) {
            comment.setCaretakerId(profileId);
        } else {
            comment.setCompanyId(profileId);
        }
        if (request.parentId() != null) {
            ProviderComment parent = commentRepository.findById(request.parentId()).orElse(null);
            boolean sameProfile = parent != null && (profile == Profile.CARETAKER
                    ? Integer.valueOf(profileId).equals(parent.getCaretakerId())
                    : Integer.valueOf(profileId).equals(parent.getCompanyId()));
            if (!sameProfile) {
                throw new InvalidInputException(Map.of("parentId", "Komentaras, į kurį atsakote, nerastas šiame profilyje"));
            }
            if (parent.isRemoved()) {
                throw new InvalidInputException(Map.of("parentId", "Į pašalintą komentarą atsakyti negalima"));
            }
            comment.setParent(parent);
        }
        comment.setAuthor(userRepository.findById(actor.id()).orElseThrow());
        comment.setBody(request.body().trim());
        return toResponse(commentRepository.save(comment), actor, List.of());
    }

    @Transactional
    public CommentResponse edit(AuthUser actor, int id, String body) {
        ProviderComment comment = find(id);
        if (comment.isRemoved()) {
            throw new BusinessRuleException("Pašalinto komentaro redaguoti negalima");
        }
        if (comment.getAuthor().getId() != actor.id()) {
            throw new ForbiddenException("Redaguoti galima tik savo komentarą");
        }
        comment.setBody(body.trim());
        comment.setEditedAt(LocalDateTime.now());
        return toResponse(comment, actor, List.of());
    }

    @Transactional
    public void remove(AuthUser actor, int id, boolean hard) {
        actor.requireAdmin();
        ProviderComment comment = find(id);
        if (hard) {
            deleteBranch(comment);
        } else {
            comment.setRemoved(true);
        }
    }

    // Used when a caretaker or a company is deleted: its comments go with it.
    @Transactional
    public void deleteAllOf(Profile profile, int profileId) {
        List<ProviderComment> all = profile == Profile.CARETAKER
                ? commentRepository.findByCaretakerIdOrderByCreatedAtAscIdAsc(profileId)
                : commentRepository.findByCompanyIdOrderByCreatedAtAscIdAsc(profileId);
        deleteNewestFirst(all);
    }

    // ---------------------------------------------------------------- helpers

    // The comment and every answer below it. MySQL stops a cascade after 15 levels, and the thread has no depth limit,
    // so the rows are deleted here: the newest first (an answer always has a bigger id than its parent).
    private void deleteBranch(ProviderComment root) {
        List<ProviderComment> all = root.getCaretakerId() != null
                ? commentRepository.findByCaretakerIdOrderByCreatedAtAscIdAsc(root.getCaretakerId())
                : commentRepository.findByCompanyIdOrderByCreatedAtAscIdAsc(root.getCompanyId());
        Map<Integer, List<ProviderComment>> children = new HashMap<>();
        for (ProviderComment c : all) {
            if (c.getParent() != null) {
                children.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>()).add(c);
            }
        }
        List<ProviderComment> branch = new ArrayList<>();
        List<ProviderComment> todo = new ArrayList<>(List.of(root));
        while (!todo.isEmpty()) {
            ProviderComment next = todo.remove(todo.size() - 1);
            branch.add(next);
            todo.addAll(children.getOrDefault(next.getId(), List.of()));
        }
        deleteNewestFirst(branch);
    }

    private void deleteNewestFirst(List<ProviderComment> comments) {
        List<ProviderComment> sorted = new ArrayList<>(comments);
        sorted.sort((a, b) -> Integer.compare(b.getId(), a.getId()));
        for (ProviderComment c : sorted) {
            commentRepository.delete(c);
            commentRepository.flush();      // one by one: a child is gone before its parent
        }
    }

    private ProviderComment find(int id) {
        return commentRepository.findById(id).orElseThrow(() -> new NotFoundException("Komentaras nerastas: " + id));
    }

    private void checkProfile(Profile profile, int profileId) {
        boolean exists = profile == Profile.CARETAKER ? caretakerRepository.existsById(profileId)
                : companyRepository.existsById(profileId);
        if (!exists) {
            throw new NotFoundException((profile == Profile.CARETAKER ? "Prižiūrėtojas" : "Įmonė") + " nerasta: " + profileId);
        }
    }

    // A child always has a bigger id than its parent. So going from the biggest id to the smallest, the children
    // of a comment are already built when its turn comes. No recursion: a very deep thread cannot overflow the stack.
    private List<CommentResponse> toTree(List<ProviderComment> all, AuthUser actor) {
        List<ProviderComment> byIdDesc = new ArrayList<>(all);
        byIdDesc.sort((a, b) -> Integer.compare(b.getId(), a.getId()));
        Map<Integer, LinkedList<CommentResponse>> children = new HashMap<>();
        LinkedList<CommentResponse> top = new LinkedList<>();
        for (ProviderComment comment : byIdDesc) {
            List<CommentResponse> replies = children.getOrDefault(comment.getId(), new LinkedList<>());
            CommentResponse response = toResponse(comment, actor, replies);
            if (comment.getParent() == null) {
                top.addFirst(response);
            } else {
                children.computeIfAbsent(comment.getParent().getId(), k -> new LinkedList<>()).addFirst(response);
            }
        }
        return top;
    }

    private CommentResponse toResponse(ProviderComment c, AuthUser actor, List<CommentResponse> replies) {
        User author = c.getAuthor();
        boolean hidden = c.isRemoved();
        return new CommentResponse(c.getId(), c.getCaretakerId(), c.getCompanyId(),
                hidden ? null : author.getId(), hidden ? null : author.getFullName(), hidden ? null : author.getRole(),
                c.getParent() == null ? null : c.getParent().getId(), hidden ? null : c.getBody(),
                c.getCreatedAt(), c.getEditedAt(), c.getEditedAt() != null, hidden,
                !hidden && author.getId() == actor.id(), replies);
    }
}
