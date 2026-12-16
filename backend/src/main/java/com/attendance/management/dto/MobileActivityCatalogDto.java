package com.attendance.management.dto;

import java.util.List;

/** Mobile activity category/item selection DTOs backed by dbo.LookupCategory/dbo.Lookup. */
public final class MobileActivityCatalogDto {

    private MobileActivityCatalogDto() {
    }

    public record Category(
            String id,
            String code,
            String name,
            boolean active,
            int displayOrder) {
    }

    public record Item(
            String categoryId,
            String categoryCode,
            String id,
            String code,
            String name,
            boolean active,
            int displayOrder) {
    }

    public record Selection(
            String categoryCode,
            String categoryName,
            String itemCode,
            String itemName) {
    }

    public record CategoryList(List<Category> data) {
    }

    public record ItemList(List<Item> data) {
    }
}