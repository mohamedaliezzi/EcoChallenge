package com.ecochallenge.util;

import com.ecochallenge.exception.BadRequestException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.*;

/** Pagination sécurisée : page/size bornés, tri exclusivement sur colonnes en whitelist. */
public final class PaginationUtil {
    private PaginationUtil() {}

    public record Spec(int page, int size, String sortColumn, String direction, String orderBySql) {}

    /** Format accepté : "colonne,asc" ou "colonne,desc" (ou "colonne" : asc par défaut). */
    public static Spec parse(Integer page, Integer size, String sort,
                             Map<String, String> columnWhitelist, String defaultColumn, String defaultDirection) {
        int p = page == null ? 0 : page;
        int s = size == null ? 20 : size;
        if (p < 0) throw new BadRequestException("page must be >= 0");
        if (s < 1 || s > 100) throw new BadRequestException("size must be between 1 and 100");
        String column = defaultColumn;
        String dir = defaultDirection;
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",", 2);
            column = parts[0].trim();
            if (!columnWhitelist.containsKey(column)) {
                throw new BadRequestException("Invalid sort column: " + column);
            }
            if (parts.length == 2) {
                dir = parts[1].trim().toLowerCase(Locale.ROOT);
                if (!dir.equals("asc") && !dir.equals("desc")) {
                    throw new BadRequestException("sort direction must be asc or desc");
                }
            } else {
                dir = defaultDirection;
            }
        }
        String orderBy = columnWhitelist.get(column) + " " + dir.toUpperCase(Locale.ROOT);
        return new Spec(p, s, column, dir.toUpperCase(Locale.ROOT), orderBy);
    }

    /** Exécute COUNT + SELECT ORDER BY/LIMIT en SQL en n'injectant que des expressions de la whitelist. */
    public static Map<String, Object> queryPage(JdbcTemplate jdbc, String selectFromWhere, String countSql,
                                                Object[] args, Spec spec, String tieBreakerSql) {
        Integer total = jdbc.queryForObject(countSql, Integer.class, args);
        long totalElements = total == null ? 0 : total;
        String orderBy = spec.orderBySql() + (tieBreakerSql == null ? "" : ", " + tieBreakerSql);
        List<Map<String, Object>> rows = jdbc.queryForList(
                selectFromWhere + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?",
                append(args, spec.size(), spec.page() * spec.size()));
        return pageResult(rows, totalElements, spec);
    }

    /** Pagination générique d'une liste déjà filtrée (préserve les DTO et les filtres métier). */
    public static <T> Map<String, Object> paginate(List<T> items, Spec spec, Map<String, Comparator<T>> comparators) {
        Comparator<T> comparator = comparators.get(spec.sortColumn());
        if (comparator == null) throw new BadRequestException("Invalid sort column: " + spec.sortColumn());
        if ("DESC".equals(spec.direction())) comparator = comparator.reversed();
        List<T> sorted = new ArrayList<>(items);
        sorted.sort(comparator);
        int from = Math.min(spec.page() * spec.size(), sorted.size());
        int to = Math.min(from + spec.size(), sorted.size());
        return pageResult(new ArrayList<>(sorted.subList(from, to)), sorted.size(), spec);
    }

    /** Pagination d'une liste de lignes Map (filtres conservés, tri sur clé en whitelist). */
    public static Map<String, Object> paginateMaps(List<Map<String, Object>> items, Spec spec, Map<String, String> whitelist) {
        String key = whitelist.get(spec.sortColumn());
        if (key == null) throw new BadRequestException("Invalid sort column: " + spec.sortColumn());
        Comparator<Map<String, Object>> cmp = (a, b) -> compareValues(a.get(key), b.get(key));
        return paginate(items, spec, Map.of(spec.sortColumn(), cmp));
    }

    private static int compareValues(Object a, Object b) {
        if (a == null && b == null) return 0;
        if (a == null) return 1;
        if (b == null) return -1;
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        return String.valueOf(a).compareTo(String.valueOf(b));
    }

    public static boolean requested(Integer page, Integer size) {
        return page != null || size != null;
    }

    private static Map<String, Object> pageResult(List<?> content, long totalElements, Spec spec) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("content", content);
        out.put("page", spec.page());
        out.put("size", spec.size());
        out.put("totalElements", totalElements);
        out.put("totalPages", (int) Math.ceil((double) totalElements / spec.size()));
        out.put("sort", spec.sortColumn() + "," + spec.direction().toLowerCase(Locale.ROOT));
        return out;
    }

    private static Object[] append(Object[] args, Object... more) {
        Object[] out = Arrays.copyOf(args, args.length + more.length);
        System.arraycopy(more, 0, out, args.length, more.length);
        return out;
    }
}
