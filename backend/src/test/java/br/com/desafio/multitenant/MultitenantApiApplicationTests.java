package br.com.desafio.multitenant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MultitenantApiApplicationTests {

    @Test
    void applicationDeclaresSpringBootConfiguration() {
        assertTrue(MultitenantApiApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }
}
