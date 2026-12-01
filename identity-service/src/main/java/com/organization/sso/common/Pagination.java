package com.organization.sso.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class Pagination {

    private Pagination() {
    }

    public static Pageable pageable(int page, int size, int maxSize, String defaultSort) {
        int safeSize = Math.max(1, Math.min(size, maxSize));
        int safePage = Math.max(0, page);
        return PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, defaultSort));
    }
}
