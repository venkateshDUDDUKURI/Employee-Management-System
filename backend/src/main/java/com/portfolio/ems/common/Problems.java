package com.portfolio.ems.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import java.util.Map;

@RestControllerAdvice
public class Problems {
    public static ProblemDetail detail(ApiException error) {
        var problem = ProblemDetail.forStatusAndDetail(error.status, error.getMessage());
        problem.setProperty("code", error.code);
        problem.setProperty("requestId", RequestContext.id());
        return problem;
    }

    public static void write(ObjectMapper mapper, HttpServletResponse response, ApiException error) throws IOException {
        response.setStatus(error.status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), detail(error));
    }

    @ExceptionHandler(ApiException.class)
    ProblemDetail api(ApiException error) {
        return detail(error);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail fields(MethodArgumentNotValidException error) {
        var problem = detail(ApiException.bad("One or more fields are invalid."));
        problem.setTitle("Validation failed");
        problem.setProperty("fieldErrors", error.getBindingResult().getFieldErrors().stream()
                .map(field -> Map.of("field", field.getField(), "message", field.getDefaultMessage())).toList());
        return problem;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, ConstraintViolationException.class})
    ProblemDetail invalid() {
        return detail(ApiException.bad("The request contains missing or invalid values."));
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class})
    ProblemDetail stale() {
        return detail(ApiException.conflict("STALE_VERSION", "This record changed. Reload it and try again."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail constraint() {
        return detail(ApiException.conflict("DATA_CONFLICT", "The record duplicates an existing value or is still referenced."));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail denied() {
        return detail(ApiException.forbidden());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception error) {
        if (error instanceof ErrorResponse webError) {
            var status = HttpStatus.valueOf(webError.getStatusCode().value());
            return detail(new ApiException(status, status == HttpStatus.BAD_REQUEST ? "VALIDATION_ERROR" : status.name(),
                    status.getReasonPhrase()));
        }
        LoggerFactory.getLogger(Problems.class).atError().addKeyValue("requestId", RequestContext.id())
                .addKeyValue("exception", error.getClass().getName()).log("Unhandled API error");
        return detail(new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred."));
    }
}
