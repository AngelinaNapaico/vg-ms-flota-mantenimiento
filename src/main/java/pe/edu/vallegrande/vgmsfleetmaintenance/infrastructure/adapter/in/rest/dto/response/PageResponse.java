package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.adapter.in.rest.dto.response;

import pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo.PageResult;

import java.util.List;
import java.util.function.Function;

/**
 * Immutable paginated REST response contract for bounded collection listings.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public PageResponse {
        content = content != null ? List.copyOf(content) : List.of();
    }

    public static <D, T> PageResponse<T> from(PageResult<D> result, Function<D, T> mapper) {
        List<T> mapped = result.content().stream().map(mapper).toList();
        return new PageResponse<>(
                mapped,
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages());
    }
}
