package com.miva.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * A class style the studio teaches, e.g. Bachata. Table: dance_class
 * (Named "...Entity" because com.miva.classes.DanceClass is the JSON shape the API returns.)
 */
@Entity
@Table(name = "dance_class")
public class DanceClassEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String slug;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ClassCategory category;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = false, length = 60)
    private String level;

    // Spanish versions for the website's Spanish page (null = show the English text). See com.miva.i18n.Lang.
    @Column(name = "name_es", length = 100)
    private String nameEs;

    @Column(name = "description_es", length = 1000)
    private String descriptionEs;

    @Column(name = "level_es", length = 60)
    private String levelEs;

    @Column(name = "duration_min", nullable = false)
    private int durationMin;

    @Column(name = "default_capacity", nullable = false)
    private int defaultCapacity = 20;

    /** Price of one class in US dollars, e.g. 18.00; null = not set yet */
    @Column(precision = 8, scale = 2)
    private BigDecimal price;

    /** Cost of each class when the student takes 4 classes, in US dollars, e.g. 16.00 (4 classes = 4 x this); null = not set yet */
    @Column(name = "price_4_classes", precision = 8, scale = 2)
    private BigDecimal price4Classes;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    /** When the card's photo (table class_image) was last uploaded; null = the class has no photo */
    @Column(name = "image_updated_at")
    private Instant imageUpdatedAt;

    /** The card's button: false = "Register" (this class only), true = "Register mixed classes" (every class) */
    @Column(name = "register_mixed", nullable = false)
    private boolean registerMixed;

    @OneToMany(mappedBy = "danceClass")
    @OrderBy("dayOfWeek ASC, startTime ASC")
    private List<ClassSchedule> schedules = new ArrayList<>();

    protected DanceClassEntity() {
    }

    public DanceClassEntity(String slug, String name, ClassCategory category, String description,
                            String level, int durationMin) {
        this.slug = slug;
        this.name = name;
        this.category = category;
        this.description = description;
        this.level = level;
        this.durationMin = durationMin;
    }

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public ClassCategory getCategory() { return category; }
    public String getDescription() { return description; }
    public String getLevel() { return level; }
    public int getDurationMin() { return durationMin; }
    public int getDefaultCapacity() { return defaultCapacity; }
    public BigDecimal getPrice() { return price; }
    public BigDecimal getPrice4Classes() { return price4Classes; }
    public boolean isActive() { return active; }
    public int getSortOrder() { return sortOrder; }
    public Instant getCreatedAt() { return createdAt; }
    public List<ClassSchedule> getSchedules() { return schedules; }
    public Instant getImageUpdatedAt() { return imageUpdatedAt; }
    public void setImageUpdatedAt(Instant imageUpdatedAt) { this.imageUpdatedAt = imageUpdatedAt; }

    /**
     * Where the website loads the card's photo, e.g. "/api/classes/bachata/image?v=1803992400000", or null
     * when there is none. The ?v= part changes with each upload, so browsers may keep a photo for good.
     */
    public String getImageUrl() {
        return imageUpdatedAt == null ? null : "/api/classes/" + slug + "/image?v=" + imageUpdatedAt.toEpochMilli();
    }

    public String getNameEs() { return nameEs; }
    public String getDescriptionEs() { return descriptionEs; }
    public String getLevelEs() { return levelEs; }
    public void setNameEs(String nameEs) { this.nameEs = blankToNull(nameEs); }
    public void setDescriptionEs(String descriptionEs) { this.descriptionEs = blankToNull(descriptionEs); }
    public void setLevelEs(String levelEs) { this.levelEs = blankToNull(levelEs); }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public void setName(String name) { this.name = name; }
    public void setCategory(ClassCategory category) { this.category = category; }
    public void setDescription(String description) { this.description = description; }
    public void setLevel(String level) { this.level = level; }
    public void setDurationMin(int durationMin) { this.durationMin = durationMin; }
    public void setDefaultCapacity(int defaultCapacity) { this.defaultCapacity = defaultCapacity; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setPrice4Classes(BigDecimal price4Classes) { this.price4Classes = price4Classes; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isRegisterMixed() { return registerMixed; }
    public void setRegisterMixed(boolean registerMixed) { this.registerMixed = registerMixed; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
