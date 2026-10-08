package com.assistiveconnect.service;

import com.assistiveconnect.dto.EmergencyContactRequest;
import com.assistiveconnect.dto.EmergencyContactResponse;
import com.assistiveconnect.entity.EmergencyContact;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.EmergencyContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EmergencyContactService {

    private final EmergencyContactRepository contactRepository;

    public List<EmergencyContactResponse> getMyContacts(User currentUser) {
        return contactRepository.findByUserId(currentUser.getId())
                .stream()
                .map(EmergencyContactResponse::new)
                .toList();
    }

    public EmergencyContactResponse addContact(User currentUser, EmergencyContactRequest request) {
        EmergencyContact contact = EmergencyContact.builder()
                .user(currentUser)
                .name(request.getName())
                .phone(request.getPhone())
                .relationship(request.getRelationship())
                .email(request.getEmail())
                .primaryContact(request.isPrimaryContact())
                .build();

        return new EmergencyContactResponse(contactRepository.save(contact));
    }

    public EmergencyContactResponse updateContact(User currentUser, Long contactId, EmergencyContactRequest request) {
        EmergencyContact contact = contactRepository.findByIdAndUserId(contactId, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Emergency contact not found"));

        contact.setName(request.getName());
        contact.setPhone(request.getPhone());
        contact.setRelationship(request.getRelationship());
        contact.setEmail(request.getEmail());
        contact.setPrimaryContact(request.isPrimaryContact());

        return new EmergencyContactResponse(contactRepository.save(contact));
    }

    public void deleteContact(User currentUser, Long contactId) {
        EmergencyContact contact = contactRepository.findByIdAndUserId(contactId, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Emergency contact not found"));
        contactRepository.delete(contact);
    }
}