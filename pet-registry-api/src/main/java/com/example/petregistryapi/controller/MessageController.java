package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.MessageDtos.EditMessageRequest;
import com.example.petregistryapi.dto.MessageDtos.MessageRequest;
import com.example.petregistryapi.dto.MessageDtos.MessageResponse;
import com.example.petregistryapi.dto.MessageDtos.Participant;
import com.example.petregistryapi.dto.MessageDtos.UnreadSummary;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Map;

// Messages on a reservation (requirement 10).
@RestController
@RequestMapping("/api")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping("/reservations/{id}/messages")
    public List<MessageResponse> list(AuthUser actor, @PathVariable int id) {
        return messageService.list(actor, id);
    }

    // The people the caller can write to in this reservation
    @GetMapping("/reservations/{id}/participants")
    public List<Participant> participants(AuthUser actor, @PathVariable int id) {
        return messageService.participants(actor, id);
    }

    @PostMapping("/reservations/{id}/messages")
    public ResponseEntity<MessageResponse> send(AuthUser actor, @PathVariable int id,
                                                @Valid @RequestBody MessageRequest body) {
        MessageResponse created = messageService.send(actor, id, body);
        return ResponseEntity.created(URI.create("/api/messages/" + created.id())).body(created);
    }

    // Marks the caller's unread messages of this reservation as read. Answer: {"marked": 3}
    @PatchMapping("/reservations/{id}/messages/read")
    public Map<String, Integer> markRead(AuthUser actor, @PathVariable int id) {
        return Map.of("marked", messageService.markRead(actor, id));
    }

    // Unread messages of the caller: the total and the number per reservation
    @GetMapping("/messages/unread")
    public UnreadSummary unread(AuthUser actor) {
        return messageService.unread(actor);
    }

    @PutMapping("/messages/{id}")
    public MessageResponse edit(AuthUser actor, @PathVariable int id, @Valid @RequestBody EditMessageRequest body) {
        return messageService.edit(actor, id, body.body());
    }

    @DeleteMapping("/messages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(AuthUser actor, @PathVariable int id) {
        messageService.delete(actor, id);
    }
}
