package com.miva.classes;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.miva.domain.ClassCategoryRepository;

/** V3 renames the first category; its classes move with it. */
@SpringBootTest
class CategoryRenameTest {

    @Autowired private ClassController classController;
    @Autowired private ClassCategoryRepository categories;

    @Test
    void firstCategoryIsMivaFitness() {
        assertThat(categories.findById(1L).orElseThrow().getName()).isEqualTo("MIVA Fitness");
        assertThat(classController.list())
                .filteredOn(c -> c.id().equals("barre") || c.id().equals("ballet"))
                .extracting(DanceClass::category)
                .containsOnly("MIVA Fitness");
    }
}
