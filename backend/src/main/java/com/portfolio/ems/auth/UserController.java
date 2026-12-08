package com.portfolio.ems.auth;

import com.portfolio.ems.common.Paging.Envelope;
import com.portfolio.ems.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import static com.portfolio.ems.auth.AuthDtos.*;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final AccountService accounts;

    public UserController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    Envelope<Account> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
                           @RequestParam(defaultValue = "email,asc") String sort) {
        return accounts.list(page, size, sort);
    }

    @GetMapping("/{id}")
    Account get(@PathVariable @Positive long id) {
        return accounts.get(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Account> create(@AuthenticationPrincipal CurrentUser actor, @Valid @RequestBody Provision input) {
        var created = accounts.provision(actor.id(), input);
        return ResponseEntity.created(URI.create("/api/v1/users/" + created.id())).body(created);
    }

    @PatchMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    Account change(@AuthenticationPrincipal CurrentUser actor, @PathVariable @Positive long id,
                   @Valid @RequestBody ChangeAccount input) {
        return accounts.change(actor.id(), id, input);
    }

    @PostMapping(path = "/{id}/reset-password", consumes = MediaType.APPLICATION_JSON_VALUE)
    PasswordResult reset(@AuthenticationPrincipal CurrentUser actor, @PathVariable @Positive long id,
                               @Valid @RequestBody Reset input) {
        accounts.reset(actor.id(), id, input);
        return new PasswordResult("Temporary password set.");
    }
}
