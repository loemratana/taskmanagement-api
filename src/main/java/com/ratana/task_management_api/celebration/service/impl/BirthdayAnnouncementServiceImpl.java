package com.ratana.task_management_api.celebration.service.impl;

import com.ratana.task_management_api.celebration.entity.BirthdayAnnouncement;
import com.ratana.task_management_api.celebration.event.BirthdayAnnouncedEvent;
import com.ratana.task_management_api.celebration.repository.BirthdayAnnouncementRepository;
import com.ratana.task_management_api.celebration.service.BirthdayAnnouncementService;
import com.ratana.task_management_api.celebration.service.CelebrationCircle;
import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import com.ratana.task_management_api.user.util.BirthdayPrivacy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class BirthdayAnnouncementServiceImpl implements BirthdayAnnouncementService {

    private final UserRepository userRepository;
    private final BirthdayAnnouncementRepository announcementRepository;
    private final CelebrationCircle circle;
    private final BusinessClock businessClock;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
    public int announceToday() {
        LocalDate today = businessClock.today();
        // A 29 February birthday is celebrated on the 28th in other years: same month either way.
        List<User> birthdays = userRepository.findByBirthMonth(today.getMonthValue()).stream()
                .filter(User::isAccountEnabled)
                .filter(user -> BirthdayPrivacy.isBirthday(user.getDateOfBirth(), today))
                .filter(user -> !announcementRepository.existsByUserIdAndBirthdayYear(user.getId(), today.getYear()))
                .toList();
        for (User person : birthdays) {
            announcementRepository.save(BirthdayAnnouncement.builder()
                    .userId(person.getId())
                    .birthdayYear(today.getYear())
                    .announcedAt(businessClock.now())
                    .build());
            List<User> celebrants = circle.celebrantsOf(person);
            events.publishEvent(new BirthdayAnnouncedEvent(person.getId(), person.getFullName(),
                    celebrants.stream().map(User::getId).toList()));
            log.info("Birthday of {} announced to {} people", person.getId(), celebrants.size());
        }
        return birthdays.size();
    }
}
