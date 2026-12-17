package com.paycircle.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    @RestController
    static class ThrowingController {
        @GetMapping("/t/not-found")
        void notFound() { throw new ResourceNotFoundException("Group not found with id: 7"); }

        @GetMapping("/t/bad-request")
        void badRequest() { throw new BadRequestException("Total percentage must equal 100%"); }

        @GetMapping("/t/forbidden")
        void forbidden() { throw new UnauthorizedException("Not a member of this group"); }

        @GetMapping("/t/bad-credentials")
        void badCredentials() { throw new BadCredentialsException("raw"); }

        @GetMapping("/t/access-denied")
        void accessDenied() { throw new AccessDeniedException("raw"); }

        @GetMapping("/t/boom")
        void boom() { throw new IllegalStateException("SQL [select * from users] failed"); }

        @GetMapping("/t/param")
        String param(@RequestParam int month) { return "ok" + month; }

        @GetMapping("/t/no-resource")
        @SuppressWarnings("deprecation")
        void noResource() throws Exception {
            throw new org.springframework.web.servlet.resource.NoResourceFoundException(
                    org.springframework.http.HttpMethod.GET, "favicon.ico");
        }

        @PostMapping("/t/body")
        String body(@RequestBody java.util.Map<String, Object> body) { return "ok"; }
    }

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("ResourceNotFoundException -> 404 with message and path")
    void notFound() throws Exception {
        mockMvc.perform(get("/t/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Group not found with id: 7"))
                .andExpect(jsonPath("$.path").value("/t/not-found"));
    }

    @Test
    @DisplayName("BadRequestException -> 400")
    void badRequest() throws Exception {
        mockMvc.perform(get("/t/bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Total percentage must equal 100%"));
    }

    @Test
    @DisplayName("UnauthorizedException and AccessDeniedException -> 403")
    void forbidden() throws Exception {
        mockMvc.perform(get("/t/forbidden")).andExpect(status().isForbidden());
        mockMvc.perform(get("/t/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied: You do not have permission to perform this action"));
    }

    @Test
    @DisplayName("BadCredentialsException -> 401 with a generic message")
    void badCredentials() throws Exception {
        mockMvc.perform(get("/t/bad-credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email/phone or password"));
    }

    @Test
    @DisplayName("Unexpected exceptions -> 500 without internal details")
    void unexpected() throws Exception {
        mockMvc.perform(get("/t/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected server error occurred"));
    }

    @Test
    @DisplayName("Missing or mistyped query params -> 400")
    void badParams() throws Exception {
        mockMvc.perform(get("/t/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing required parameter: month"));
        mockMvc.perform(get("/t/param").param("month", "december"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'month'"));
    }

    @Test
    @DisplayName("Malformed JSON -> 400")
    void malformedJson() throws Exception {
        mockMvc.perform(post("/t/body").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed JSON request body"));
    }

    @Test
    @DisplayName("Wrong HTTP method -> 405")
    void wrongMethod() throws Exception {
        mockMvc.perform(post("/t/not-found")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    @DisplayName("Unknown path (NoResourceFoundException) -> 404, not 500")
    void unknownPath() throws Exception {
        mockMvc.perform(get("/t/no-resource"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No endpoint found for GET /t/no-resource"));
    }
}
