package br.com.desafio.multitenant.auth.api;

import br.com.desafio.multitenant.auth.application.AuthenticationService;
import br.com.desafio.multitenant.shared.error.ApiProblemDetail;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica um usuário e emite um JWT")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário autenticado"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Requisição inválida",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = """
                                    {"type":"urn:problem:validation-error","title":"Dados inválidos","status":400,"detail":"A requisição contém campos inválidos.","instance":"/api/v1/auth/login","code":"VALIDATION_ERROR","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123","fieldErrors":{"username":"Username é obrigatório"}}
                                    """))),
            @ApiResponse(
                    responseCode = "401",
                    description = "Credenciais inválidas",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = """
                                    {"type":"urn:problem:invalid-credentials","title":"Credenciais inválidas","status":401,"detail":"Usuário ou senha inválidos.","instance":"/api/v1/auth/login","code":"INVALID_CREDENTIALS","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
                                    """))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(LoginResponse.from(
                authenticationService.authenticate(request.username(), request.password())));
    }

    @GetMapping("/me")
    @Operation(summary = "Retorna o usuário autenticado sem ampliar as permissões do JWT")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário autenticado"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Token ausente, inválido ou expirado",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = """
                                    {"type":"urn:problem:authentication-required","title":"Autenticação necessária","status":401,"detail":"É necessário informar um token válido.","instance":"/api/v1/auth/me","code":"AUTHENTICATION_REQUIRED","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
                                    """))),
            @ApiResponse(
                    responseCode = "403",
                    description = "Acesso negado",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public ResponseEntity<MeResponse> me(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(MeResponse.from(authenticationService.getCurrentUser(jwt)));
    }
}
