package com.miva.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A group of classes, e.g. "Barre & Ballet". Table: class_category */
@Entity
@Table(name = "class_category")
public class ClassCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String slug;

    @Column(nullable = false, length = 100)
    private String name;

    /** Spanish name for the website's Spanish page; null = show the English name. */
    @Column(name = "name_es", length = 100)
    private String nameEs;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ClassCategory() {
    }

    public ClassCategory(String slug, String name, int sortOrder) {
        this.slug = slug;
        this.name = name;
        this.sortOrder = sortOrder;
    }

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public int getSortOrder() { return sortOrder; }

    public String getNameEs() { return nameEs; }
    public void setNameEs(String nameEs) { this.nameEs = nameEs == null || nameEs.isBlank() ? null : nameEs.trim(); }

    public void setName(String name) { this.name = name; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
