package com.miva.classes;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Every API route lives under /api so Nginx can forward it to Spring Boot. */
@RestController
@RequestMapping("/api/classes")
public class ClassController {

    private final ClassCatalog catalog;

    public ClassController(ClassCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<DanceClass> list() {
        return catalog.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<DanceClass> get(@PathVariable String id) {
        return catalog.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * The photo on a class's card. Its address (DanceClass.imageUrl) changes with every upload, so
     * browsers and Nginx may keep it for a year. The type was checked from the bytes when uploaded.
     */
    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        return catalog.image(id)
                .map(image -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(image.getContentType()))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                        .body(image.getData()))
                .orElse(ResponseEntity.notFound().build());
    }
}
