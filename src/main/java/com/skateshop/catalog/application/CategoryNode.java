package com.skateshop.catalog.application;

import java.util.List;

/** Navigation tree node (mega menu, PLP sidebar, admin selects). */
public record CategoryNode(Long id, String name, String slug, Long parentId, int sortOrder, List<CategoryNode> children) {

    public boolean isRoot() {
        return parentId == null;
    }

    public String art() {
        return ProductArt.kind(slug, null);
    }

    public int hue() {
        return ProductArt.hue(id == null ? 0 : id * 3);
    }
}
