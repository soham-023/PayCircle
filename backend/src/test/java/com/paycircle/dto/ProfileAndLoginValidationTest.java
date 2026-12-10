package com.paycircle.dto;

import com.paycircle.enums.GroupCategory;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileAndLoginValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static <T> Set<String> invalidFields(Set<ConstraintViolation<T>> violations) {
        return violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    @Test
    void loginRejectsOversizedPassword() {
        LoginRequest request = LoginRequest.builder()
                .usernameOrPhone("user@example.com")
                .password("p".repeat(129))
                .build();
        assertThat(invalidFields(validator.validate(request))).containsExactly("password");
    }

    @Test
    void profileAcceptsHttpsAvatarAndBlankAvatar() {
        assertThat(validator.validate(UpdateProfileRequest.builder()
                .avatarUrl("https://cdn.example.com/a.png").build())).isEmpty();
        assertThat(validator.validate(UpdateProfileRequest.builder().avatarUrl("").build())).isEmpty();
    }

    @Test
    void profileRejectsNonHttpAvatar() {
        UpdateProfileRequest request = UpdateProfileRequest.builder()
                .avatarUrl("javascript:alert(1)")
                .build();
        assertThat(invalidFields(validator.validate(request))).containsExactly("avatarUrl");
    }

    @Test
    void groupRejectsMalformedInitialMemberPhone() {
        CreateGroupRequest request = CreateGroupRequest.builder()
                .name("Goa Trip")
                .category(GroupCategory.values()[0])
                .initialMemberPhones(List.of("+919876543211", "abc"))
                .build();
        assertThat(validator.validate(request)).isNotEmpty();
    }
}
