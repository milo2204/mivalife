package com.miva.classes;

import java.util.List;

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
}
