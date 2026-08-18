package br.com.desafio.multitenant.tenant.infrastructure;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TenantContextTest {

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    @Test
    void storesAndReturnsRequiredTenant() {
        TenantContext.setTenantId("unimed-curitiba");

        assertEquals("unimed-curitiba", TenantContext.getRequiredTenantId());
    }

    @Test
    void rejectsNullOrBlankTenant() {
        assertThrows(IllegalArgumentException.class, () -> TenantContext.setTenantId(null));
        assertThrows(IllegalArgumentException.class, () -> TenantContext.setTenantId("   "));
    }

    @Test
    void failsWhenNoTenantWasSelected() {
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                TenantContext::getRequiredTenantId
        );

        assertEquals("Nenhum tenant foi selecionado para a requisição atual.", exception.getMessage());
    }

    @Test
    void clearRemovesCurrentTenant() {
        TenantContext.setTenantId("unimed-curitiba");

        TenantContext.clear();

        assertThrows(IllegalStateException.class, TenantContext::getRequiredTenantId);
    }

    @Test
    void tenantIsNotInheritedByAnotherThread() throws InterruptedException {
        TenantContext.setTenantId("unimed-curitiba");
        AtomicReference<Throwable> result = new AtomicReference<>();
        Thread otherThread = new Thread(() -> {
            try {
                TenantContext.getRequiredTenantId();
            } catch (Throwable exception) {
                result.set(exception);
            }
        });

        otherThread.start();
        otherThread.join();

        assertInstanceOf(IllegalStateException.class, result.get());
        assertEquals("unimed-curitiba", TenantContext.getRequiredTenantId());
    }
}
