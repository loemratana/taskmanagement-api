package com.ratana.task_management_api.task.repository;

import com.ratana.task_management_api.task.enums.SubmissionStatus;
import com.ratana.task_management_api.task.entity.TaskSubmission;
import com.ratana.task_management_api.user.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskSubmissionRepository extends JpaRepository<TaskSubmission, UUID> {

    @EntityGraph(attributePaths = {"files", "submittedBy", "reviewedBy"})
    List<TaskSubmission> findByTaskIdOrderByRoundDesc(UUID taskId);

    @EntityGraph(attributePaths = {"files", "submittedBy", "reviewedBy", "task"})
    Optional<TaskSubmission> findByIdAndTaskId(UUID id, UUID taskId);

    /** Only to-one paths here: fetching the files collection with paging would page in memory. */
    @EntityGraph(attributePaths = {"task", "submittedBy", "reviewedBy"})
    Page<TaskSubmission> findBySubmittedById(UUID submittedById, Pageable pageable);

    @EntityGraph(attributePaths = {"task", "submittedBy", "reviewedBy"})
    Page<TaskSubmission> findBySubmittedByIdAndStatus(UUID submittedById, SubmissionStatus status, Pageable pageable);

    // "Active account", as User#isAccountEnabled, for the creator, the reviewer and the department manager.
    String CREATOR_ACTIVE = "(c.status = :activeStatus AND c.active = true)";
    String REVIEWER_ACTIVE = "(r.status = :activeStatus AND r.active = true)";
    String MANAGER_ACTIVE = "(m.status = :activeStatus AND m.active = true)";

    /** Who a pending submission is reported to: mirrors Task#reportsTo. Expects aliases s, t, c, r, d, m. */
    String REPORTED_TO = " WHERE s.status = :status AND t.active = true AND s.submittedBy.id <> :userId"
            + " AND ((c.id = :userId AND " + CREATOR_ACTIVE + ")"
            + " OR (r.id = :userId AND " + REVIEWER_ACTIVE + ")"
            // Neither the creator nor the named reviewer is active any more: the department manager reviews.
            // A null status counts as inactive (COALESCE), like the Java rule.
            + " OR (d.active = true AND m.id = :userId AND " + MANAGER_ACTIVE
            + " AND (c.id IS NULL OR COALESCE(c.status, 'INACTIVE') <> :activeStatus OR c.active = false)"
            + " AND (r.id IS NULL OR COALESCE(r.status, 'INACTIVE') <> :activeStatus OR r.active = false)))";

    String REPORTED_TO_JOINS = " JOIN s.task t LEFT JOIN t.creator c LEFT JOIN t.reviewer r"
            + " LEFT JOIN t.department d LEFT JOIN d.manager m";

    /**
     * Review queue: submissions on active tasks reported to the user (Task#reportsTo): ones they
     * created or were named reviewer of, and, as department manager, ones whose creator and reviewer
     * are no longer active. Never their own. The joins are LEFT so a missing reviewer doesn't hide a task.
     */
    @EntityGraph(attributePaths = {"task", "submittedBy", "reviewedBy"})
    @Query(value = "SELECT s FROM TaskSubmission s" + REPORTED_TO_JOINS + REPORTED_TO,
            countQuery = "SELECT COUNT(s) FROM TaskSubmission s" + REPORTED_TO_JOINS + REPORTED_TO)
    Page<TaskSubmission> findPendingReportedTo(@Param("status") SubmissionStatus status, @Param("userId") UUID userId,
                                               @Param("activeStatus") UserStatus activeStatus, Pageable pageable);

    /** User performance source: every submission the user made, with its task for date filtering. */
    @EntityGraph(attributePaths = {"task"})
    List<TaskSubmission> findAllBySubmittedById(UUID submittedById);

    /** Performance leaderboard source: every submission on the given tasks, whoever made it. */
    @Query("SELECT s FROM TaskSubmission s WHERE s.task.id IN :taskIds")
    List<TaskSubmission> findByTaskIds(@Param("taskIds") Collection<UUID> taskIds);

    boolean existsByTaskIdAndStatus(UUID taskId, SubmissionStatus status);

    @Query("select coalesce(max(s.round), 0) from TaskSubmission s where s.task.id = :taskId")
    int findMaxRound(@Param("taskId") UUID taskId);

    /** Records the Telegram group message that posted the submission (columns are read-only for JPA). */
    @Modifying
    @Transactional
    @Query(value = "UPDATE task_submissions SET telegram_chat_id = :chatId, telegram_message_id = :messageId "
            + "WHERE id = :id", nativeQuery = true)
    void saveTelegramMessage(@Param("id") UUID id, @Param("chatId") String chatId,
                             @Param("messageId") Long messageId);
}
