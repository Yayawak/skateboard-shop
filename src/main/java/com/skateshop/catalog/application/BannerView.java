package com.skateshop.catalog.application;

import com.skateshop.catalog.domain.Banner;

public record BannerView(Long id, String eyebrow, String title, String subtitle, String imageKey, String videoUrl,
                         String linkUrl, String ctaLabel, String theme, int sortOrder, boolean active) {

    static BannerView of(Banner b) {
        return new BannerView(b.getId(), b.getEyebrow(), b.getTitle(), b.getSubtitle(), b.getImageKey(),
                b.getVideoUrl(), b.getLinkUrl(), b.getCtaLabel(), b.getTheme(), b.getSortOrder(), b.isActive());
    }

    /** YouTube embed id if videoUrl is a YouTube link. */
    public String youtubeId() {
        if (videoUrl == null) {
            return null;
        }
        var m = java.util.regex.Pattern.compile("(?:v=|youtu\\.be/|embed/)([A-Za-z0-9_-]{11})").matcher(videoUrl);
        return m.find() ? m.group(1) : null;
    }
}
