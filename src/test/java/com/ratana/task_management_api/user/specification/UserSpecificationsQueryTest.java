package com.ratana.task_management_api.user.specification;

import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs the leaderboard's member query against the real database (read-only). */
@SpringBootTest
@Transactional(readOnly = true)
class UserSpecificationsQueryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Department + position + enabled keeps exactly the matching enabled users")
    void leaderboardMembers_matchInMemoryRule() {
        List<User> all = userRepository.findAll();
        all.stream()
                .filter(user -> user.getDepartment() != null)
                .limit(10)
                .forEach(sample -> {
                    UUID departmentId = sample.getDepartment().getId();
                    UUID positionId = sample.getPosition() != null ? sample.getPosition().getId() : null;
                    long expected = all.stream()
                            .filter(User::isAccountEnabled)
                            .filter(user -> user.getDepartment() != null && user.getDepartment().getId().equals(departmentId))
                            .filter(user -> positionId == null
                                    || (user.getPosition() != null && user.getPosition().getId().equals(positionId)))
                            .count();
                    Specification<User> spec = UserSpecifications.inDepartment(departmentId)
                            .and(UserSpecifications.hasPosition(positionId))
                            .and(UserSpecifications.accountEnabled())
                            .and(UserSpecifications.fetchPosition());
                    assertThat(userRepository.findAll(spec)).as("department %s position %s", departmentId, positionId)
                            .hasSize((int) expected);
                });
    }
}
