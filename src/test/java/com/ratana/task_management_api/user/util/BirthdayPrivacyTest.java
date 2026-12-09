package com.ratana.task_management_api.user.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.user.dto.response.UserResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BirthdayPrivacyTest {

    private static final UUID SOKHA = UUID.randomUUID();
    private static final LocalDate BORN = LocalDate.of(1998, 12, 7);
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void signIn(UUID id, String... authorities) {
        List<GrantedAuthority> granted = Arrays.stream(authorities)
                .<GrantedAuthority>map(SimpleGrantedAuthority::new).toList();
        UserPrincipal principal = new UserPrincipal(id, "x@example.com", "x", null, granted, true);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, granted));
    }

    private JsonNode sokhaAsJson() throws Exception {
        UserResponse response = UserResponse.builder().id(SOKHA).dateOfBirth(BORN)
                .birthday(BirthdayPrivacy.birthday(BORN)).age(BirthdayPrivacy.age(BORN, LocalDate.of(2026, 12, 7))).build();
        return json.readTree(json.writeValueAsString(response));
    }

    @Test
    @DisplayName("Teammates get the birthday and age, but not the full date")
    void teammate() throws Exception {
        signIn(UUID.randomUUID());
        JsonNode node = sokhaAsJson();
        assertThat(node.get("dateOfBirth").isNull()).isTrue();
        assertThat(node.get("birthday").asText()).isEqualTo("12-07");
        assertThat(node.get("age").asInt()).isEqualTo(28);
    }

    @Test
    @DisplayName("The person and admins get the full date")
    void selfAndAdmin() throws Exception {
        signIn(SOKHA);
        assertThat(sokhaAsJson().get("dateOfBirth").asText()).isEqualTo("1998-12-07");

        signIn(UUID.randomUUID(), "users:update");
        assertThat(sokhaAsJson().get("dateOfBirth").asText()).isEqualTo("1998-12-07");
    }

    @Test
    @DisplayName("Age counts whole years; a 29 February birthday falls on the 28th in other years")
    void ageAndLeapDay() {
        assertThat(BirthdayPrivacy.age(BORN, LocalDate.of(2026, 12, 6))).isEqualTo(27);
        assertThat(BirthdayPrivacy.age(BORN, LocalDate.of(2026, 12, 7))).isEqualTo(28);
        assertThat(BirthdayPrivacy.age(null, LocalDate.of(2026, 12, 7))).isNull();

        LocalDate leapDay = LocalDate.of(2000, 2, 29);
        assertThat(BirthdayPrivacy.isBirthday(leapDay, LocalDate.of(2027, 2, 28))).isTrue();
        assertThat(BirthdayPrivacy.isBirthday(leapDay, LocalDate.of(2028, 2, 28))).isFalse();
        assertThat(BirthdayPrivacy.isBirthday(leapDay, LocalDate.of(2028, 2, 29))).isTrue();
    }
}
