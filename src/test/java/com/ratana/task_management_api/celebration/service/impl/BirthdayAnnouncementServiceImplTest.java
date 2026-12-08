package com.ratana.task_management_api.celebration.service.impl;

import com.ratana.task_management_api.celebration.entity.BirthdayAnnouncement;
import com.ratana.task_management_api.celebration.event.BirthdayAnnouncedEvent;
import com.ratana.task_management_api.celebration.repository.BirthdayAnnouncementRepository;
import com.ratana.task_management_api.celebration.service.CelebrationCircle;
import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.enums.UserStatus;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BirthdayAnnouncementServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");

    private final UserRepository userRepository = mock(UserRepository.class);
    private final BirthdayAnnouncementRepository announcementRepository = mock(BirthdayAnnouncementRepository.class);
    private final CelebrationCircle circle = mock(CelebrationCircle.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);

    private BirthdayAnnouncementServiceImpl serviceOn(LocalDate today) {
        BusinessClock clock = BusinessClock.fixed(today.atTime(8, 0).atZone(ZONE).toInstant(), ZONE);
        return new BirthdayAnnouncementServiceImpl(userRepository, announcementRepository, circle, clock, events);
    }

    @Test
    @DisplayName("Announces today's birthdays once, to the people who celebrate them, skipping inactive people")
    void announcesOnce() {
        User sokha = user("Sokha", LocalDate.of(1998, 12, 8));
        User alreadyDone = user("Dara", LocalDate.of(1990, 12, 8));
        User notToday = user("Vibol", LocalDate.of(1990, 12, 9));
        User inactive = user("Left", LocalDate.of(1990, 12, 8));
        inactive.setStatus(UserStatus.INACTIVE);
        User colleague = user("Lina", null);
        when(userRepository.findByBirthMonth(12)).thenReturn(List.of(sokha, alreadyDone, notToday, inactive));
        when(announcementRepository.existsByUserIdAndBirthdayYear(alreadyDone.getId(), 2026)).thenReturn(true);
        when(circle.celebrantsOf(sokha)).thenReturn(List.of(colleague));

        int announced = serviceOn(LocalDate.of(2026, 12, 8)).announceToday();

        assertThat(announced).isEqualTo(1);
        ArgumentCaptor<BirthdayAnnouncement> saved = ArgumentCaptor.forClass(BirthdayAnnouncement.class);
        verify(announcementRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(sokha.getId());
        assertThat(saved.getValue().getBirthdayYear()).isEqualTo(2026);
        verify(events).publishEvent(new BirthdayAnnouncedEvent(sokha.getId(), "Sokha", List.of(colleague.getId())));
    }

    @Test
    @DisplayName("A 29 February birthday is announced on the 28th in other years")
    void leapDay() {
        User leap = user("Leap", LocalDate.of(2000, 2, 29));
        when(userRepository.findByBirthMonth(2)).thenReturn(List.of(leap));
        when(announcementRepository.existsByUserIdAndBirthdayYear(any(), anyInt())).thenReturn(false);
        when(circle.celebrantsOf(leap)).thenReturn(List.of());

        assertThat(serviceOn(LocalDate.of(2027, 2, 28)).announceToday()).isEqualTo(1);
        verify(events, times(1)).publishEvent(any(BirthdayAnnouncedEvent.class));
        verify(announcementRepository).existsByUserIdAndBirthdayYear(eq(leap.getId()), eq(2027));
    }

    private static User user(String name, LocalDate dateOfBirth) {
        User user = new User();
        user.setId(UUID.nameUUIDFromBytes(name.getBytes()));
        user.setFullName(name);
        user.setDateOfBirth(dateOfBirth);
        return user;
    }
}
