package com.ratana.task_management_api.celebration.service.impl;

import com.ratana.task_management_api.celebration.dto.CelebrationResponse;
import com.ratana.task_management_api.celebration.dto.CelebrationWishResponse;
import com.ratana.task_management_api.celebration.dto.ReceivedWishResponse;
import com.ratana.task_management_api.celebration.dto.SendWishRequest;
import com.ratana.task_management_api.celebration.entity.CelebrationWish;
import com.ratana.task_management_api.celebration.enums.CelebrationOccasion;
import com.ratana.task_management_api.celebration.event.CelebrationWishSentEvent;
import com.ratana.task_management_api.celebration.repository.CelebrationWishRepository;
import com.ratana.task_management_api.celebration.service.CelebrationCircle;
import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.common.exception.DuplicateResourceException;
import com.ratana.task_management_api.common.pagination.PageResponse;
import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.organization.repository.DepartmentRepository;
import com.ratana.task_management_api.performance.entity.PerformanceAward;
import com.ratana.task_management_api.performance.entity.PerformanceAwardEntry;
import com.ratana.task_management_api.performance.enums.PerformancePeriod;
import com.ratana.task_management_api.performance.repository.PerformanceAwardRepository;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CelebrationServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);
    private static final UUID DEPARTMENT_ID = UUID.randomUUID();

    @Mock private UserRepository userRepository;
    @Mock private PerformanceAwardRepository awardRepository;
    @Mock private CelebrationWishRepository wishRepository;
    @Mock private ApplicationEventPublisher events;
    @Mock private DepartmentRepository departmentRepository;

    private CelebrationServiceImpl service;
    private final User me = user("Dara", LocalDate.of(1995, 3, 1));
    private final User sokha = user("Sokha", LocalDate.of(1998, 12, 7));
    private final User vibol = user("Vibol", null);

    @BeforeEach
    void setUp() {
        BusinessClock clock = BusinessClock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE);
        service = new CelebrationServiceImpl(userRepository, awardRepository, wishRepository, clock, events,
                new CelebrationCircle(userRepository, departmentRepository));
        when(userRepository.findById(me.getId())).thenReturn(Optional.of(me));
        when(userRepository.findByDepartmentId(DEPARTMENT_ID)).thenReturn(List.of(me, sokha, vibol));
        when(userRepository.findUserByManagerId(me.getId())).thenReturn(List.of());
        when(awardRepository.findRecent(eq(Set.of(DEPARTMENT_ID)), any(Instant.class))).thenReturn(List.of());
        when(wishRepository.findByOccasionKeyInOrderByCreatedAtDesc(anyCollection())).thenReturn(List.of());
    }

    private static User user(String name, LocalDate dateOfBirth) {
        User user = new User();
        user.setId(UUID.nameUUIDFromBytes(name.getBytes()));
        user.setFullName(name);
        user.setDateOfBirth(dateOfBirth);
        Department department = Department.builder().name("IT").build();
        department.setId(DEPARTMENT_ID);
        user.setDepartment(department);
        return user;
    }

    private UserPrincipal principal(User user) {
        return new UserPrincipal(user.getId(), user.getFullName() + "@example.com", "x", DEPARTMENT_ID, List.of(), true);
    }

    @Test
    @DisplayName("Today: a teammate's birthday and this week's top 3, with wishes and the viewer's own")
    void today() {
        PerformanceAward award = PerformanceAward.builder().id(UUID.randomUUID()).departmentId(DEPARTMENT_ID)
                .period(PerformancePeriod.MONTHLY).periodYear(2026).periodNumber(11).build();
        award.setEntries(List.of(
                PerformanceAwardEntry.builder().rank(1).userId(vibol.getId()).fullName("Vibol").build(),
                PerformanceAwardEntry.builder().rank(4).userId(me.getId()).fullName("Dara").build()));
        when(awardRepository.findRecent(eq(Set.of(DEPARTMENT_ID)), any(Instant.class))).thenReturn(List.of(award));
        CelebrationWish wish = CelebrationWish.builder().id(UUID.randomUUID()).occasion(CelebrationOccasion.BIRTHDAY)
                .occasionKey("BIRTHDAY-2026").recipientId(sokha.getId()).senderId(me.getId())
                .message("Happy birthday!").reaction("🎂").createdAt(Instant.now()).build();
        when(wishRepository.findByOccasionKeyInOrderByCreatedAtDesc(anyCollection())).thenReturn(List.of(wish));
        when(userRepository.findAllById(anyCollection())).thenReturn(List.of(me));

        List<CelebrationResponse> celebrations = service.today(principal(me));

        assertThat(celebrations).hasSize(2);
        CelebrationResponse birthday = celebrations.get(0);
        assertThat(birthday.occasion()).isEqualTo(CelebrationOccasion.BIRTHDAY);
        assertThat(birthday.person().fullName()).isEqualTo("Sokha");
        assertThat(birthday.mine()).isFalse();
        assertThat(birthday.age()).isEqualTo(28);
        assertThat(birthday.wishCount()).isEqualTo(1);
        assertThat(birthday.myWish().senderName()).isEqualTo("Dara");

        CelebrationResponse top = celebrations.get(1);
        assertThat(top.occasion()).isEqualTo(CelebrationOccasion.TOP_PERFORMER);
        assertThat(top.occasionKey()).isEqualTo("AWARD-" + award.getId());
        assertThat(top.rank()).isEqualTo(1);
        assertThat(top.age()).isNull();
        assertThat(top.periodLabel()).isEqualTo("November 2026");
        assertThat(top.myWish()).isNull();
    }

    @Test
    @DisplayName("Send: saves the wish and notifies the person after commit")
    void send() {
        when(wishRepository.save(any(CelebrationWish.class))).thenAnswer(invocation -> {
            CelebrationWish saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        CelebrationWishResponse response = service.sendWish(principal(me),
                new SendWishRequest("BIRTHDAY-2026", sokha.getId(), "  Have a great day!  ", "💐", "confetti-burst"));

        assertThat(response.message()).isEqualTo("Have a great day!");
        assertThat(response.reaction()).isEqualTo("💐");
        assertThat(response.sticker()).isEqualTo("confetti-burst");
        ArgumentCaptor<CelebrationWishSentEvent> event = ArgumentCaptor.forClass(CelebrationWishSentEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().recipientId()).isEqualTo(sokha.getId());
        assertThat(event.getValue().title()).isEqualTo("🎂 Dara wished you a happy birthday");
        assertThat(event.getValue().message()).isEqualTo("💐 Have a great day!");
    }

    @Test
    @DisplayName("Send: the reaction and sticker are optional; the notification is then just the message")
    void sendMessageOnly() {
        when(wishRepository.save(any(CelebrationWish.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CelebrationWishResponse response = service.sendWish(principal(me),
                new SendWishRequest("BIRTHDAY-2026", sokha.getId(), "Happy birthday!", "  ", null));

        assertThat(response.reaction()).isNull();
        assertThat(response.sticker()).isNull();
        ArgumentCaptor<CelebrationWishSentEvent> event = ArgumentCaptor.forClass(CelebrationWishSentEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().message()).isEqualTo("Happy birthday!");
    }

    @Test
    @DisplayName("Send: refuses yourself, someone not celebrating today, and a second wish")
    void sendRefused() {
        assertThatThrownBy(() -> service.sendWish(principal(me),
                new SendWishRequest("BIRTHDAY-2026", me.getId(), "Happy birthday!", null, null)))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.sendWish(principal(me),
                new SendWishRequest("BIRTHDAY-2026", vibol.getId(), "Happy birthday!", null, null)))
                .isInstanceOf(BadRequestException.class);

        when(wishRepository.existsByOccasionKeyAndRecipientIdAndSenderId(anyString(), eq(sokha.getId()), eq(me.getId())))
                .thenReturn(true);
        assertThatThrownBy(() -> service.sendWish(principal(me),
                new SendWishRequest("BIRTHDAY-2026", sokha.getId(), "Happy birthday!", null, null)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(wishRepository, never()).save(any());
    }

    @Test
    @DisplayName("Received: every wish to you, newest first, labelled with what it was for, also after it ended")
    void receivedWishes() {
        PerformanceAward award = PerformanceAward.builder().id(UUID.randomUUID()).departmentId(DEPARTMENT_ID)
                .period(PerformancePeriod.MONTHLY).periodYear(2026).periodNumber(10).build();
        award.setEntries(List.of(PerformanceAwardEntry.builder().rank(2).userId(me.getId()).fullName("Dara").build()));
        CelebrationWish forAward = wish(CelebrationOccasion.TOP_PERFORMER, "AWARD-" + award.getId(), "Well deserved!");
        CelebrationWish forBirthday = wish(CelebrationOccasion.BIRTHDAY, "BIRTHDAY-2025", "Happy birthday!");
        CelebrationWish forDeletedAward = wish(CelebrationOccasion.TOP_PERFORMER, "AWARD-" + UUID.randomUUID(), "Congrats!");
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(wishRepository.findByRecipientId(eq(me.getId()), pageable.capture())).thenAnswer(invocation ->
                new PageImpl<>(List.of(forAward, forBirthday, forDeletedAward), invocation.getArgument(1), 3));
        when(userRepository.findAllById(anyCollection())).thenReturn(List.of(sokha));
        when(awardRepository.findWithEntriesByIdIn(anyCollection())).thenReturn(List.of(award));

        PageResponse<ReceivedWishResponse> page = service.receivedWishes(principal(me), 0, 500);

        assertThat(pageable.getValue().getPageSize()).isEqualTo(CelebrationServiceImpl.MAX_PAGE_SIZE);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").isDescending()).isTrue();
        assertThat(page.getContent()).extracting(ReceivedWishResponse::occasionLabel)
                .containsExactly("October 2026", "Birthday 2025", "Top performer");
        assertThat(page.getContent()).extracting(ReceivedWishResponse::rank).containsExactly(2, null, null);
        assertThat(page.getContent().get(0).wish().senderName()).isEqualTo("Sokha");
        assertThat(page.getContent().get(0).wish().message()).isEqualTo("Well deserved!");
    }

    @Test
    @DisplayName("Received: only award keys name an award")
    void awardId() {
        UUID id = UUID.randomUUID();
        assertThat(CelebrationServiceImpl.awardId("AWARD-" + id)).isEqualTo(id);
        assertThat(CelebrationServiceImpl.awardId("AWARD-not-a-uuid")).isNull();
        assertThat(CelebrationServiceImpl.awardId("BIRTHDAY-2026")).isNull();
    }

    private CelebrationWish wish(CelebrationOccasion occasion, String key, String message) {
        return CelebrationWish.builder().id(UUID.randomUUID()).occasion(occasion).occasionKey(key)
                .recipientId(me.getId()).senderId(sokha.getId()).message(message).createdAt(Instant.now()).build();
    }
}
