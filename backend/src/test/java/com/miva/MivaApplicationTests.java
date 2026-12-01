package com.miva;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.miva.classes.ClassController;

@SpringBootTest
class MivaApplicationTests {

    @Autowired
    private ClassController classController;

    @Test
    void contextLoadsAndListsAllSixClasses() {
        assertThat(classController.list()).hasSize(6);
    }

    @Test
    void unknownClassReturns404() {
        assertThat(classController.get("tango").getStatusCode().value()).isEqualTo(404);
    }
}
