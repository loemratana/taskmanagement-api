package com.ratana.task_management_api.task.service.impl;

import com.ratana.task_management_api.task.service.TaskAuditService;
import com.ratana.task_management_api.task.service.TaskAuthorizationService;
import com.ratana.task_management_api.task.service.TaskGroupService;
import com.ratana.task_management_api.task.service.TaskSubmissionService;
import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.infrastructure.storage.StorageService;
import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.task.dto.request.SubmitWorkRequest;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskSubmission;
import com.ratana.task_management_api.task.enums.SubmissionStatus;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.event.TaskEvent;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.task.repository.TaskSubmissionRepository;
import com.ratana.task_management_api.task.workflow.TaskWorkflowService;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Submitting work: auto-start, the late-reason rule, the new round and the move to review. */
@ExtendWith(MockitoExtension.class)
class TaskSubmissionServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    @Mock private TaskSubmissionRepository submissionRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private UserRepository userRepository;
    @Mock private StorageService storageService;
    @Mock private TaskWorkflowService taskWorkflowService;
    @Mock private TaskAuthorizationService taskAuthorizationService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private TaskAuditService taskAuditService;
    @Mock private TaskGroupService taskGroupService;

    private TaskSubmissionService service;
    private final UUID actorId = UUID.randomUUID();
    private final UserPrincipal actor = mock(UserPrincipal.class);

    @BeforeEach
    void setUp() {
        BusinessClock clock = BusinessClock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        service = new TaskSubmissionServiceImpl(submissionRepository, taskRepository, userRepository, storageService,
                taskWorkflowService, taskAuthorizationService, eventPublisher, taskAuditService, taskGroupService, clock);
        lenient().when(actor.getId()).thenReturn(actorId);
        TransactionSynchronizationManager.initSynchronization();   // submit registers a rollback cleanup
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private Task givenTask(TaskStatus status, LocalDate dueDate) {
        Task task = Task.builder().id(UUID.randomUUID()).title("Report").status(status).dueDate(dueDate).build();
        when(taskRepository.findById(task.getId())).thenReturn(Optional.of(task));
        return task;
    }

    private void givenSavesWork(Task task) {
        User submitter = new User();
        submitter.setId(actorId);
        submitter.setFullName("Dara");
        when(userRepository.getReferenceById(actorId)).thenReturn(submitter);
        when(submissionRepository.findMaxRound(task.getId())).thenReturn(1);
        when(submissionRepository.saveAndFlush(any(TaskSubmission.class))).thenAnswer(call -> {
            TaskSubmission submission = call.getArgument(0);
            submission.setId(UUID.randomUUID());
            return submission;
        });
    }

    private static SubmitWorkRequest request(String lateReason) {
        SubmitWorkRequest request = new SubmitWorkRequest();
        request.setNote("Done, see the note");
        request.setLateReason(lateReason);
        return request;
    }

    @Test
    @DisplayName("A TODO task is auto-started, then moved to review as the next round")
    void submit_onTime_autoStartsAndMovesToReview() {
        Task task = givenTask(TaskStatus.TODO, TODAY);   // due today is still on time
        givenSavesWork(task);

        service.submit(task.getId(), request(null), actor);

        InOrder workflow = inOrder(taskWorkflowService);
        workflow.verify(taskWorkflowService).assertCanChangeStatus(task, TaskStatus.IN_PROGRESS, actor);
        workflow.verify(taskWorkflowService).assertCanChangeStatus(task, TaskStatus.IN_REVIEW, actor);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_REVIEW);

        ArgumentCaptor<TaskSubmission> saved = ArgumentCaptor.forClass(TaskSubmission.class);
        verify(submissionRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getRound()).isEqualTo(2);
        assertThat(saved.getValue().isLate()).isFalse();
        assertThat(saved.getValue().getLateReason()).isNull();
        verify(taskRepository).save(task);
        verify(eventPublisher).publishEvent(any(TaskEvent.class));
    }

    @Test
    @DisplayName("Past the due date without a reason: refused before anything is saved")
    void submit_lateWithoutReason_refused() {
        Task task = givenTask(TaskStatus.IN_PROGRESS, TODAY.minusDays(1));

        assertThatThrownBy(() -> service.submit(task.getId(), request("  "), actor))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("reason for the late submission");
        verify(submissionRepository, never()).saveAndFlush(any());
        verify(eventPublisher, never()).publishEvent(any());
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("Past the due date with a reason: saved as late with the trimmed reason")
    void submit_lateWithReason_recorded() {
        Task task = givenTask(TaskStatus.IN_PROGRESS, TODAY.minusDays(1));
        givenSavesWork(task);

        service.submit(task.getId(), request("  Printer broke  "), actor);

        ArgumentCaptor<TaskSubmission> saved = ArgumentCaptor.forClass(TaskSubmission.class);
        verify(submissionRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().isLate()).isTrue();
        assertThat(saved.getValue().getLateReason()).isEqualTo("Printer broke");
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_REVIEW);
    }

    @Test
    @DisplayName("Own task with no reviewer: submitting completes it, nobody reviews")
    void submit_ownTask_closesWithoutReview() {
        Task task = givenTask(TaskStatus.IN_PROGRESS, TODAY);
        givenSavesWork(task);
        User self = new User();
        self.setId(actorId);
        task.setCreator(self);

        TaskSubmission submission = submitAndCapture(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.DONE);
        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.APPROVED);
        assertThat(submission.getReviewedAt()).isNotNull();
        verify(taskWorkflowService).assertCanChangeStatus(task, TaskStatus.APPROVED, actor);
        verify(taskWorkflowService).assertCanChangeStatus(task, TaskStatus.DONE, actor);
    }

    @Test
    @DisplayName("Task someone else created: the submission waits in review for them")
    void submit_assignedTask_waitsForCreator() {
        Task task = givenTask(TaskStatus.IN_PROGRESS, TODAY);
        givenSavesWork(task);
        User creator = new User();
        creator.setId(UUID.randomUUID());
        task.setCreator(creator);

        TaskSubmission submission = submitAndCapture(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_REVIEW);
        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.PENDING);
        verify(taskWorkflowService, never()).assertCanChangeStatus(task, TaskStatus.DONE, actor);
    }

    @Test
    @DisplayName("Own task with a named reviewer: the submission waits for that reviewer")
    void submit_ownTaskWithReviewer_waitsForReviewer() {
        Task task = givenTask(TaskStatus.IN_PROGRESS, TODAY);
        givenSavesWork(task);
        User self = new User();
        self.setId(actorId);
        User reviewer = new User();
        reviewer.setId(UUID.randomUUID());
        task.setCreator(self);
        task.setReviewer(reviewer);

        submitAndCapture(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_REVIEW);
    }

    @Test
    @DisplayName("Own task whose reviewer has left: no one else to send it to, so submitting completes it")
    void submit_ownTaskReviewerInactive_closes() {
        Task task = givenTask(TaskStatus.IN_PROGRESS, TODAY);
        givenSavesWork(task);
        User self = new User();
        self.setId(actorId);
        User reviewer = new User();
        reviewer.setId(UUID.randomUUID());
        reviewer.setActive(false);
        task.setCreator(self);
        task.setReviewer(reviewer);

        submitAndCapture(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.DONE);
    }

    @Test
    @DisplayName("Department manager standing in for a creator who left submits their own work: it completes")
    void submit_standInManagersOwnWork_closes() {
        Task task = givenTask(TaskStatus.IN_PROGRESS, TODAY);
        givenSavesWork(task);
        User creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setActive(false);
        User manager = new User();
        manager.setId(actorId);
        Department department = new Department();
        department.setId(UUID.randomUUID());
        department.setManager(manager);
        task.setCreator(creator);
        task.setDepartment(department);

        submitAndCapture(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.DONE);
    }

    @Test
    @DisplayName("Creator left and nobody can stand in: the work waits in review, it is never auto-approved")
    void submit_nobodyToReview_waits() {
        Task task = givenTask(TaskStatus.IN_PROGRESS, TODAY);
        givenSavesWork(task);
        User creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setActive(false);
        task.setCreator(creator);

        TaskSubmission submission = submitAndCapture(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_REVIEW);
        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.PENDING);
    }

    private TaskSubmission submitAndCapture(Task task) {
        service.submit(task.getId(), request(null), actor);
        ArgumentCaptor<TaskSubmission> saved = ArgumentCaptor.forClass(TaskSubmission.class);
        verify(submissionRepository).saveAndFlush(saved.capture());
        return saved.getValue();
    }
}
