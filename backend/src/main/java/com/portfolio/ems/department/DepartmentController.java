package com.portfolio.ems.department;

import com.portfolio.ems.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;
import static com.portfolio.ems.department.DepartmentService.*;

@RestController
@RequestMapping("/api/v1/departments")
public class DepartmentController {
    private final DepartmentService departments;

    public DepartmentController(DepartmentService departments) {
        this.departments = departments;
    }

    @GetMapping
    List<View> list() {
        return departments.list();
    }

    @GetMapping("/{id}")
    View get(@PathVariable @Positive long id) {
        return departments.get(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<View> create(@AuthenticationPrincipal CurrentUser actor, @Valid @RequestBody Create input) {
        var view = departments.create(actor.id(), input);
        return ResponseEntity.created(URI.create("/api/v1/departments/" + view.id())).body(view);
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    View update(@AuthenticationPrincipal CurrentUser actor, @PathVariable @Positive long id, @Valid @RequestBody Update input) {
        return departments.update(actor.id(), id, input);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@AuthenticationPrincipal CurrentUser actor, @PathVariable @Positive long id,
                                @RequestParam @PositiveOrZero long version) {
        departments.delete(actor.id(), id, version);
        return ResponseEntity.noContent().build();
    }
}
