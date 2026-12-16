package com.miva.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The photo on a class's card. Table: class_image, one row per class at most (its id is the class's).
 * DanceClassEntity.imageUpdatedAt tells whether a class has one without loading it.
 */
@Entity
@Table(name = "class_image")
public class ClassImage {

    @Id
    @Column(name = "dance_class_id")
    private Long danceClassId;

    /** image/jpeg, image/png or image/webp: checked from the bytes when uploaded */
    @Column(name = "content_type", nullable = false, length = 30)
    private String contentType;

    @Column(nullable = false)
    private byte[] data;

    protected ClassImage() {
    }

    public ClassImage(Long danceClassId, String contentType, byte[] data) {
        this.danceClassId = danceClassId;
        this.contentType = contentType;
        this.data = data;
    }

    public Long getDanceClassId() { return danceClassId; }
    public String getContentType() { return contentType; }
    public byte[] getData() { return data; }

    public void replace(String contentType, byte[] data) {
        this.contentType = contentType;
        this.data = data;
    }
}
