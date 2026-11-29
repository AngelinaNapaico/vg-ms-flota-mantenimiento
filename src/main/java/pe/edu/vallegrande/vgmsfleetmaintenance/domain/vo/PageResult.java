package pe.edu.vallegrande.vgmsfleetmaintenance.domain.vo;

import java.util.List;

/**
 * Immutable bounded page result returned by domain query ports.
 */
public record PageResult<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public PageResult {
        content = content != null ? List.copyOf(content) : List.of();
    }

    public static <T> PageResult<T> of(List<T> items, PageRequest request, long totalElements) {
        PageRequest effective = request != null ? request : PageRequest.defaults();
        int computedPages = totalElements == 0
                ? 0
                : (int) Math.ceil((double) totalElements / effective.size());
        return new PageResult<>(items, effective.page(), effective.size(), totalElements, computedPages);
    }

    public static <T> PageResult<T> empty(PageRequest request) {
        PageRequest effective = request != null ? request : PageRequest.defaults();
        return new PageResult<>(List.of(), effective.page(), effective.size(), 0L, 0);
    }
}
