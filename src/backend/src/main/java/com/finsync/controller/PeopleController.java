package com.finsync.controller;

import com.finsync.security.SessionPrincipal;
import com.finsync.service.impl.PeopleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/people")
@RequiredArgsConstructor
public class PeopleController {
    private final PeopleService people;
    public record Send(@NotBlank @Email @Size(max = 254) String email, UUID groupId) {}

    @GetMapping
    public List<PeopleService.Request> list(@AuthenticationPrincipal SessionPrincipal principal) {
        return people.list(principal);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void send(@AuthenticationPrincipal SessionPrincipal principal, @Valid @RequestBody Send request) {
        people.send(principal, request.email(), request.groupId());
    }

    @PostMapping("/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@AuthenticationPrincipal SessionPrincipal principal, @PathVariable UUID id) {
        people.accept(principal, id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal SessionPrincipal principal, @PathVariable UUID id) {
        people.remove(principal, id);
    }
}
