package com.ratana.task_management_api.celebration.service;

import com.ratana.task_management_api.organization.repository.DepartmentRepository;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who celebrates whom. A person's circle is their department and its manager, the departments they
 * manage, their own manager and their direct reports. The two directions agree: {@link #celebrantsOf}
 * lists exactly the people whose {@link #circleOf} contains the person, so the birthday notification
 * reaches the same people who see the birthday in the app.
 *
 * <p>Call inside a transaction: it follows the user's lazy department and manager links.
 */
@Component
@RequiredArgsConstructor
public class CelebrationCircle {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;

    /** The viewer's own department and the active departments they manage; whose top places they see. */
    public Set<UUID> departmentsOf(User viewer) {
        Set<UUID> ids = new LinkedHashSet<>();
        if (viewer.getDepartment() != null) {
            ids.add(viewer.getDepartment().getId());
        }
        ids.addAll(departmentRepository.findActiveIdsByManagerId(viewer.getId()));
        return ids;
    }

    /** Active people whose birthdays the viewer sees, the viewer first. */
    public List<User> circleOf(User viewer) {
        Map<UUID, User> people = new LinkedHashMap<>();
        people.put(viewer.getId(), viewer);
        departmentsOf(viewer).forEach(id -> addAll(people, userRepository.findByDepartmentId(id)));
        User departmentManager = activeManagerOf(viewer);
        if (departmentManager != null) {
            people.putIfAbsent(departmentManager.getId(), departmentManager);
        }
        if (viewer.getManager() != null) {
            people.putIfAbsent(viewer.getManager().getId(), viewer.getManager());
        }
        addAll(people, userRepository.findUserByManagerId(viewer.getId()));
        return people.values().stream().filter(User::isAccountEnabled).toList();
    }

    /** Active people who see the person's birthday, the person excluded: the inverse of {@link #circleOf}. */
    public List<User> celebrantsOf(User person) {
        Map<UUID, User> people = new LinkedHashMap<>();
        if (person.getDepartment() != null) {
            addAll(people, userRepository.findByDepartmentId(person.getDepartment().getId()));
        }
        // The person's department manager sees them; members of the departments they manage see them.
        User departmentManager = activeManagerOf(person);
        if (departmentManager != null) {
            people.putIfAbsent(departmentManager.getId(), departmentManager);
        }
        departmentRepository.findActiveIdsByManagerId(person.getId())
                .forEach(id -> addAll(people, userRepository.findByDepartmentId(id)));
        if (person.getManager() != null) {
            people.putIfAbsent(person.getManager().getId(), person.getManager());
        }
        addAll(people, userRepository.findUserByManagerId(person.getId()));
        people.remove(person.getId());
        return people.values().stream().filter(User::isAccountEnabled).toList();
    }

    /** The manager of the user's department, when that department is active. */
    private static User activeManagerOf(User user) {
        return user.getDepartment() != null && user.getDepartment().isActive() ? user.getDepartment().getManager() : null;
    }

    private static void addAll(Map<UUID, User> people, Collection<User> users) {
        users.forEach(user -> people.putIfAbsent(user.getId(), user));
    }
}
