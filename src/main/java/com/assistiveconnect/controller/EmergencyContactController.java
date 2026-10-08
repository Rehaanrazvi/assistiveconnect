package com.assistiveconnect.controller;

import com.assistiveconnect.dto.EmergencyContactRequest;
import com.assistiveconnect.dto.EmergencyContactResponse;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.service.EmergencyContactService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/contacts")
@RequiredArgsConstructor
public class EmergencyContactController {

    private final EmergencyContactService contactService;

    @GetMapping
    public ResponseEntity<List<EmergencyContactResponse>> getMyContacts(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(contactService.getMyContacts(currentUser));
    }

    @PostMapping
    public ResponseEntity<EmergencyContactResponse> addContact(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody EmergencyContactRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contactService.addContact(currentUser, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EmergencyContactResponse> updateContact(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long id,
            @Valid @RequestBody EmergencyContactRequest request) {
        return ResponseEntity.ok(contactService.updateContact(currentUser, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteContact(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long id) {
        contactService.deleteContact(currentUser, id);
        return ResponseEntity.noContent().build();
    }
}