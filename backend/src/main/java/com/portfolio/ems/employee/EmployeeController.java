package com.portfolio.ems.employee;

import com.portfolio.ems.common.Paging.Envelope;
import com.portfolio.ems.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import static com.portfolio.ems.employee.EmployeeDtos.*;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {
    private final EmployeeService employees;

    public EmployeeController(EmployeeService employees) {
        this.employees = employees;
    }

    @GetMapping
    Envelope<Summary> list(@AuthenticationPrincipal CurrentUser actor, @RequestParam(defaultValue = "0") int page,
                           @RequestParam(defaultValue = "10") int size, @RequestParam(defaultValue = "lastName,asc") String sort,
                           @RequestParam(defaultValue = "") @Size(max = 150) String search,
                           @RequestParam(required = false) @Positive Long departmentId,
                           @RequestParam(required = false) EmploymentStatus status) {
        return employees.list(actor, page, size, sort, search, departmentId, status);
    }

    @GetMapping("/me")
    Detail profile(@AuthenticationPrincipal CurrentUser actor) {
        return employees.profile(actor);
    }

    @GetMapping("/{id}")
    Detail get(@AuthenticationPrincipal CurrentUser actor, @PathVariable @Positive long id) {
        return employees.get(actor, id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Detail> create(@AuthenticationPrincipal CurrentUser actor, @Valid @RequestBody Create input) {
        var created = employees.create(actor.id(), input);
        return ResponseEntity.created(URI.create("/api/v1/employees/" + created.id())).body(created);
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    Detail update(@AuthenticationPrincipal CurrentUser actor, @PathVariable @Positive long id, @Valid @RequestBody Update input) {
        return employees.update(actor, id, input);
    }

    @PatchMapping(path = "/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    Detail changeStatus(@AuthenticationPrincipal CurrentUser actor, @PathVariable @Positive long id,
                        @Valid @RequestBody ChangeStatus input) {
        return employees.status(actor, id, input);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> archive(@AuthenticationPrincipal CurrentUser actor, @PathVariable @Positive long id,
                                 @RequestParam @PositiveOrZero long version) {
        employees.status(actor, id, new ChangeStatus(EmploymentStatus.ARCHIVED, version));
        return ResponseEntity.noContent().build();
    }
}
