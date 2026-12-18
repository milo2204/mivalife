package com.miva.domain;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One slide of the home page's announcements carousel. Table: announcement (migration V18). */
@Entity
@Table(name = "announcement")
public class Announcement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String title;

    /** Formatted text under the title: HTML cleaned by com.miva.admin.RichText; null = none */
    @Column(length = 5000)
    private String body;

    @Column(name = "title_es", length = 120)
    private String titleEs;

    @Column(name = "body_es", length = 5000)
    private String bodyEs;

    /** The button's text; null = no button (then linkUrl is null too) */
    @Column(name = "link_label", length = 40)
    private String linkLabel;

    @Column(name = "link_label_es", length = 40)
    private String linkLabelEs;

    /** Where the button goes: "/#classes", "https://…"; null = no button */
    @Column(name = "link_url", length = 500)
    private String linkUrl;

    /** First day shown (studio time); null = from now on */
    @Column(name = "starts_on")
    private LocalDate startsOn;

    /** Last day shown (studio time); null = until hidden or deleted */
    @Column(name = "ends_on")
    private LocalDate endsOn;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** When the image (table announcement_image) was last uploaded; null = no image */
    @Column(name = "image_updated_at")
    private Instant imageUpdatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Announcement() {
    }

    public Announcement(String title) {
        this.title = title;
    }

    /** Shown on the website on this day: active and within its dates. */
    public boolean showsOn(LocalDate day) {
        return active && (startsOn == null || !day.isBefore(startsOn)) && (endsOn == null || !day.isAfter(endsOn));
    }

    /** "/api/announcements/3/image?v=1803992400000", or null without an image. Changes with each upload. */
    public String getImageUrl() {
        return imageUpdatedAt == null ? null : "/api/announcements/" + id + "/image?v=" + imageUpdatedAt.toEpochMilli();
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getTitleEs() { return titleEs; }
    public String getBodyEs() { return bodyEs; }
    public String getLinkLabel() { return linkLabel; }
    public String getLinkLabelEs() { return linkLabelEs; }
    public String getLinkUrl() { return linkUrl; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public boolean isActive() { return active; }
    public int getSortOrder() { return sortOrder; }
    public Instant getImageUpdatedAt() { return imageUpdatedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setTitle(String title) { this.title = title; }
    public void setBody(String body) { this.body = blankToNull(body); }
    public void setTitleEs(String titleEs) { this.titleEs = blankToNull(titleEs); }
    public void setBodyEs(String bodyEs) { this.bodyEs = blankToNull(bodyEs); }
    public void setLinkLabel(String linkLabel) { this.linkLabel = blankToNull(linkLabel); }
    public void setLinkLabelEs(String linkLabelEs) { this.linkLabelEs = blankToNull(linkLabelEs); }
    public void setLinkUrl(String linkUrl) { this.linkUrl = blankToNull(linkUrl); }
    public void setStartsOn(LocalDate startsOn) { this.startsOn = startsOn; }
    public void setEndsOn(LocalDate endsOn) { this.endsOn = endsOn; }
    public void setActive(boolean active) { this.active = active; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public void setImageUpdatedAt(Instant imageUpdatedAt) { this.imageUpdatedAt = imageUpdatedAt; }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
