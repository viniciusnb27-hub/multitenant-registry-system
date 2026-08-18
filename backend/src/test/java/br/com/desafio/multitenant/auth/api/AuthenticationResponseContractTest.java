package br.com.desafio.multitenant.auth.api;

import br.com.desafio.multitenant.auth.application.AuthenticatedUser;
import br.com.desafio.multitenant.auth.application.AuthenticationResult;
import br.com.desafio.multitenant.auth.domain.UserRole;
import br.com.desafio.multitenant.tenant.application.TenantSummary;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticationResponseContractTest {

    @Test
    void loginResponseNeverDefinesPasswordOrPasswordHashFields() {
        AuthenticatedUser authenticatedUser = new AuthenticatedUser(
                2L,
                "Osvaldo",
                "osvaldo",
                List.of(UserRole.TENANT_OPERATOR),
                List.of(new TenantSummary("unimed-curitiba", "Unimed Curitiba")));
        AuthenticationResult result = new AuthenticationResult(
                "signed.jwt", "Bearer", 3600L, authenticatedUser);
        LoginResponse response = LoginResponse.from(result);

        assertThat(recordComponentNames(LoginResponse.class))
                .doesNotContain("password", "passwordHash");
        assertThat(recordComponentNames(AuthenticatedUserResponse.class))
                .doesNotContain("password", "passwordHash");
        assertThat(response.user().username()).isEqualTo("osvaldo");
        assertThat(response.user().roles()).containsExactly("TENANT_OPERATOR");
        assertThat(response.user().tenants())
                .containsExactly(new AuthenticatedTenantResponse(
                        "unimed-curitiba", "Unimed Curitiba"));
        assertThat(response.toString())
                .doesNotContain("signed.jwt")
                .contains("accessToken=[REDACTED]");
        assertThat(result.toString())
                .doesNotContain("signed.jwt")
                .contains("accessToken=[REDACTED]");
    }

    @Test
    void loginRequestToStringNeverExposesPassword() {
        LoginRequest request = new LoginRequest("osvaldo", "Osvaldo@123");

        assertThat(request.toString())
                .doesNotContain("Osvaldo@123")
                .contains("password=[REDACTED]");
    }

    private List<String> recordComponentNames(Class<?> recordType) {
        return Arrays.stream(recordType.getRecordComponents())
                .map(component -> component.getName())
                .toList();
    }
}
