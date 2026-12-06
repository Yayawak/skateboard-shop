package com.skateshop.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "brands")
public class Brand {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(name = "logo_key")
    private String logoKey;

    private boolean featured;

    protected Brand() {}

    public Brand(String name, String slug, boolean featured) {
        update(name, slug, featured);
    }

    public void update(String name, String slug, boolean featured) {
        this.name = name.trim();
        this.slug = slug;
        this.featured = featured;
    }

    public void setLogoKey(String logoKey) {
        this.logoKey = logoKey;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getLogoKey() {
        return logoKey;
    }

    public boolean isFeatured() {
        return featured;
    }
}
