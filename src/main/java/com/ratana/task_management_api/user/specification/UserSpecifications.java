package com.ratana.task_management_api.user.specification;

import com.ratana.task_management_api.user.dto.request.UserFilterRequest;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.enums.UserStatus;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.UUID;

/** Composable user filters. Each is a no-op when its argument is null. */
public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> inDepartment(UUID departmentId) {
        return (root, query, cb) -> departmentId == null
                ? cb.conjunction()
                : cb.equal(root.get("department").get("id"), departmentId);
    }

    public static Specification<User> hasPosition(UUID positionId) {
        return (root, query, cb) -> positionId == null
                ? cb.conjunction()
                : cb.equal(root.get("position").get("id"), positionId);
    }

    /** Same rule as {@link User#isAccountEnabled()}: active and status ACTIVE. */
    public static Specification<User> accountEnabled() {
        return (root, query, cb) -> cb.and(
                cb.isTrue(root.get("active")),
                cb.equal(root.get("status"), UserStatus.ACTIVE));
    }

    /** Loads position with the users in the same query (entity queries only; a COUNT must not fetch). */
    public static Specification<User> fetchPosition() {
        return (root, query, cb) -> {
            if (query != null && query.getResultType() == User.class) {
                root.fetch("position", JoinType.LEFT);
            }
            return cb.conjunction();
        };
    }

    public static Specification<User> withKeyword(String keyword) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(keyword)) {
                return cb.conjunction();
            }
            String like = "%" + keyword.trim().toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("email")), like),
                    cb.like(cb.lower(root.get("fullName")), like));
        };
    }

    public static Specification<User> withManager(UUID managerId) {
        return (root, query, cb) -> managerId == null
                ? cb.conjunction()
                : cb.equal(root.get("manager").get("id"), managerId);
    }

    public static Specification<User> withStatus(UserStatus status) {
        return (root, query, cb) -> status == null
                ? cb.conjunction()
                : cb.equal(root.get("status"), status);
    }

    public static Specification<User> withActive(Boolean active) {
        return (root, query, cb) -> active == null
                ? cb.conjunction()
                : cb.equal(root.get("active"), active);
    }

    public static Specification<User> withRole(UUID roleId) {
        return (root, query, cb) -> {
            if (roleId == null) {
                return cb.conjunction();
            }
            Join<Object, Object> roles = root.join("roles", JoinType.INNER);
            if (query != null) {
                query.distinct(true);
            }
            return cb.equal(roles.get("id"), roleId);
        };
    }

    public static Specification<User> fromFilter(UserFilterRequest filter) {
        return withKeyword(filter.getKeyword())
                .and(inDepartment(filter.getDepartmentId()))
                .and(hasPosition(filter.getPositionId()))
                .and(withManager(filter.getManagerId()))
                .and(withStatus(filter.getUserStatus()))
                .and(withActive(filter.getActive()))
                .and(withRole(filter.getRoleId()));
    }
}
