package com.skateshop.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Home page hero slide managed by the admin (FR-CAT-09, FR-ADM-03). */
@Entity
@Table(name = "banners")
public class Banner {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String eyebrow;

    @Column(nullable = false)
    private String title;

    private String subtitle;

    @Column(name = "image_key")
    private String imageKey;

    @Column(name = "video_url")
    private String videoUrl;

    @Column(name = "link_url")
    private String linkUrl;

    @Column(name = "cta_label")
    private String ctaLabel;

    /** DARK = white text on dark art, LIGHT = ink text on light art, ORANGE = accent background. */
    @Column(nullable = false)
    private String theme = "DARK";

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    private boolean active = true;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    public Banner() {}

    public void update(String eyebrow, String title, String subtitle, String linkUrl, String ctaLabel, String theme,
                       String videoUrl, int sortOrder, boolean active) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.subtitle = subtitle;
        this.linkUrl = linkUrl;
        this.ctaLabel = ctaLabel;
        this.theme = theme == null ? "DARK" : theme;
        this.videoUrl = videoUrl == null || videoUrl.isBlank() ? null : videoUrl;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    public boolean isLive(Instant now) {
        return active && (startsAt == null || !now.isBefore(startsAt)) && (endsAt == null || now.isBefore(endsAt));
    }

    public void setImageKey(String imageKey) {
        this.imageKey = imageKey;
    }

    public Long getId() {
        return id;
    }

    public String getEyebrow() {
        return eyebrow;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public String getImageKey() {
        return imageKey;
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public String getLinkUrl() {
        return linkUrl;
    }

    public String getCtaLabel() {
        return ctaLabel;
    }

    public String getTheme() {
        return theme;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }
}
