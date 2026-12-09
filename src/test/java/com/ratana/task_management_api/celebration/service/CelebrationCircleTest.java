package com.ratana.task_management_api.celebration.service;

import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.organization.repository.DepartmentRepository;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.enums.UserStatus;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CelebrationCircleTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
    private final CelebrationCircle circle = new CelebrationCircle(userRepository, departmentRepository);
    private final List<User> everyone = new ArrayList<>();

    // Sales is managed by Mona, who sits in Management. Dara reports to Lina (IT); Sokha reports to Dara.
    private final Department sales = department("Sales");
    private final Department it = department("IT");
    private final Department management = department("Management");
    private final User mona = user("Mona", management, null);
    private final User lina = user("Lina", it, null);
    private final User dara = user("Dara", sales, lina);
    private final User sokha = user("Sokha", sales, dara);
    private final User vibol = user("Vibol", it, null);
    private final User left = user("Left", sales, null);

    @BeforeEach
    void setUp() {
        sales.setManager(mona);
        left.setStatus(UserStatus.INACTIVE);
        when(userRepository.findByDepartmentId(any())).thenAnswer(invocation -> everyone.stream()
                .filter(user -> user.getDepartment().getId().equals(invocation.getArgument(0))).toList());
        when(userRepository.findUserByManagerId(any())).thenAnswer(invocation -> everyone.stream()
                .filter(user -> user.getManager() != null && user.getManager().getId().equals(invocation.getArgument(0)))
                .toList());
        when(departmentRepository.findActiveIdsByManagerId(any())).thenAnswer(invocation ->
                invocation.getArgument(0).equals(mona.getId()) ? List.of(sales.getId()) : List.of());
    }

    @Test
    @DisplayName("A department manager outside the department sees its people and its top places")
    void managerOutsideTheDepartment() {
        assertThat(circle.departmentsOf(mona)).containsExactly(management.getId(), sales.getId());
        assertThat(circle.circleOf(mona)).extracting(User::getFullName).containsExactlyInAnyOrder("Mona", "Dara", "Sokha");
        assertThat(circle.circleOf(sokha)).extracting(User::getFullName).contains("Mona");
    }

    @Test
    @DisplayName("Inactive people are left out both ways")
    void inactive() {
        assertThat(circle.circleOf(dara)).extracting(User::getFullName).doesNotContain("Left");
        assertThat(circle.celebrantsOf(dara)).extracting(User::getFullName).doesNotContain("Left");
    }

    @Test
    @DisplayName("Who gets the birthday notification is exactly who sees the birthday, for everyone")
    void celebrantsAreTheInverseOfCircles() {
        for (User person : everyone.stream().filter(User::isAccountEnabled).toList()) {
            List<String> seeingThem = everyone.stream()
                    .filter(viewer -> viewer != person && viewer.isAccountEnabled())
                    .filter(viewer -> circle.circleOf(viewer).contains(person))
                    .map(User::getFullName)
                    .toList();
            assertThat(circle.celebrantsOf(person)).extracting(User::getFullName)
                    .as("celebrants of %s", person.getFullName())
                    .containsExactlyInAnyOrderElementsOf(seeingThem);
        }
    }

    private static Department department(String name) {
        Department department = Department.builder().name(name).build();
        department.setId(UUID.nameUUIDFromBytes(name.getBytes()));
        return department;
    }

    private User user(String name, Department department, User manager) {
        User user = new User();
        user.setId(UUID.nameUUIDFromBytes(("user-" + name).getBytes()));
        user.setFullName(name);
        user.setDepartment(department);
        user.setManager(manager);
        everyone.add(user);
        return user;
    }
}
