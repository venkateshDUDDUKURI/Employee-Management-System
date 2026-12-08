package com.portfolio.ems.common;

import org.springframework.data.domain.*;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class Paging {
    private Paging() {}

    public record Envelope<T>(List<T> content, int page, int size, long totalElements, int totalPages) {}

    public static <S,T> Envelope<T> map(Page<S> source, Function<S,T> mapper) {
        return new Envelope<>(source.getContent().stream().map(mapper).toList(), source.getNumber(),
                source.getSize(), source.getTotalElements(), source.getTotalPages());
    }

    public static Pageable request(int page, int size, String sort, Set<String> allowed) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw ApiException.bad("Use a zero-based page and a size between 1 and 100.");
        }
        String[] parts = sort.split(",", -1);
        if (parts.length != 2 || !allowed.contains(parts[0]) ||
                !(parts[1].equalsIgnoreCase("asc") || parts[1].equalsIgnoreCase("desc"))) {
            throw ApiException.bad("Invalid sort. Use a supported field followed by asc or desc.");
        }
        Sort order = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]);
        return PageRequest.of(page, size, parts[0].equals("id") ? order : order.and(Sort.by("id")));
    }
}
