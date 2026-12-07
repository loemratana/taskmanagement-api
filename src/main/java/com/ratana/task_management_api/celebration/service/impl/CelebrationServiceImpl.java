package com.ratana.task_management_api.celebration.service.impl;

import com.ratana.task_management_api.celebration.dto.CelebrationResponse;
import com.ratana.task_management_api.celebration.dto.CelebrationWishResponse;
import com.ratana.task_management_api.celebration.dto.SendWishRequest;
import com.ratana.task_management_api.celebration.entity.CelebrationWish;
import com.ratana.task_management_api.celebration.enums.CelebrationOccasion;
import com.ratana.task_management_api.celebration.event.CelebrationWishSentEvent;
import com.ratana.task_management_api.celebration.repository.CelebrationWishRepository;
import com.ratana.task_management_api.celebration.service.CelebrationService;
import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.common.exception.DuplicateResourceException;
import com.ratana.task_management_api.common.exception.ResourceNotFoundException;
import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.performance.entity.PerformanceAward;
import com.ratana.task_management_api.performance.entity.PerformanceAwardEntry;
import com.ratana.task_management_api.performance.enums.PerformancePeriod;
import com.ratana.task_management_api.performance.repository.PerformanceAwardRepository;
import com.ratana.task_management_api.performance.service.impl.PerformanceAwardServiceImpl;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import com.ratana.task_management_api.user.util.BirthdayPrivacy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class CelebrationServiceImpl implements CelebrationService {

    /** A top-3 place can be congratulated for a week after the award is published. */
    static final int TOP_PERFORMER_DAYS = 7;
    static final int TOP_PLACES = 3;
    static final int MAX_WISHES = 30;

    private final UserRepository userRepository;
    private final PerformanceAwardRepository awardRepository;
    private final CelebrationWishRepository wishRepository;
    private final BusinessClock businessClock;
    private final ApplicationEventPublisher events;

    /** Something to celebrate today, before wishes are attached. */
    record Occasion(CelebrationOccasion occasion, String key, CelebrationResponse.Person person,
                    Integer rank, Integer age, String periodLabel) {
    }

    @Override
    @Transactional(readOnly = true)
    public List<CelebrationResponse> today(UserPrincipal viewer) {
        List<Occasion> occasions = occasions(viewer);
        if (occasions.isEmpty()) {
            return List.of();
        }
        List<CelebrationWish> wishes = wishRepository.findByOccasionKeyInOrderByCreatedAtDesc(
                occasions.stream().map(Occasion::key).collect(Collectors.toSet()));
        Map<UUID, User> senders = usersById(wishes.stream().map(CelebrationWish::getSenderId).toList());

        return occasions.stream().map(occasion -> {
            List<CelebrationWishResponse> forOccasion = wishes.stream()
                    .filter(wish -> wish.getOccasionKey().equals(occasion.key())
                            && wish.getRecipientId().equals(occasion.person().id()))
                    .map(wish -> toResponse(wish, senders.get(wish.getSenderId())))
                    .toList();
            return CelebrationResponse.builder()
                    .occasion(occasion.occasion())
                    .occasionKey(occasion.key())
                    .person(occasion.person())
                    .mine(occasion.person().id().equals(viewer.getId()))
                    .rank(occasion.rank())
                    .age(occasion.age())
                    .periodLabel(occasion.periodLabel())
                    .wishCount(forOccasion.size())
                    .myWish(forOccasion.stream().filter(wish -> wish.senderId().equals(viewer.getId())).findFirst().orElse(null))
                    .wishes(forOccasion.stream().limit(MAX_WISHES).toList())
                    .build();
        }).toList();
    }

    @Override
    @Transactional
    public CelebrationWishResponse sendWish(UserPrincipal sender, SendWishRequest request) {
        if (request.recipientId().equals(sender.getId())) {
            throw new BadRequestException("You can't send a wish to yourself");
        }
        Occasion occasion = occasions(sender).stream()
                .filter(candidate -> candidate.key().equals(request.occasionKey())
                        && candidate.person().id().equals(request.recipientId()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("This celebration is over or isn't one of yours"));
        if (wishRepository.existsByOccasionKeyAndRecipientIdAndSenderId(occasion.key(), request.recipientId(), sender.getId())) {
            throw new DuplicateResourceException("You already sent a wish for this celebration");
        }

        String message = StringUtils.hasText(request.message()) ? request.message().trim() : null;
        CelebrationWish wish = wishRepository.save(CelebrationWish.builder()
                .occasion(occasion.occasion())
                .occasionKey(occasion.key())
                .recipientId(request.recipientId())
                .senderId(sender.getId())
                .gift(request.gift())
                .message(message)
                .createdAt(businessClock.now())
                .build());

        User senderUser = userRepository.findById(sender.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + sender.getId()));
        String title = occasion.occasion() == CelebrationOccasion.BIRTHDAY
                ? "🎂 " + senderUser.getFullName() + " wished you a happy birthday"
                : "🏆 " + senderUser.getFullName() + " congratulated you";
        String body = request.gift().emoji() + " " + (message != null ? message : "Sent you " + request.gift().label());
        events.publishEvent(new CelebrationWishSentEvent(wish.getId(), request.recipientId(), sender.getId(), title, body));

        log.info("Celebration wish {} from {} to {} ({})", wish.getId(), sender.getId(), request.recipientId(), occasion.key());
        return toResponse(wish, senderUser);
    }

    /** Birthdays today among the viewer's people, then this week's top 3 of their department. */
    List<Occasion> occasions(UserPrincipal viewer) {
        LocalDate today = businessClock.today();
        List<Occasion> occasions = new ArrayList<>();
        for (User person : circle(viewer)) {
            if (BirthdayPrivacy.isBirthday(person.getDateOfBirth(), today)) {
                occasions.add(new Occasion(CelebrationOccasion.BIRTHDAY, "BIRTHDAY-" + today.getYear(), person(person), null,
                        BirthdayPrivacy.age(person.getDateOfBirth(), today), null));
            }
        }
        if (viewer.getDepartmentId() != null) {
            occasions.addAll(topPerformers(viewer.getDepartmentId(), today));
        }
        return occasions;
    }

    /** Active people in the viewer's department, plus their manager and direct reports, and the viewer. */
    private Collection<User> circle(UserPrincipal viewer) {
        User me = userRepository.findById(viewer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + viewer.getId()));
        Map<UUID, User> people = new LinkedHashMap<>();
        people.put(me.getId(), me);
        if (viewer.getDepartmentId() != null) {
            userRepository.findByDepartmentId(viewer.getDepartmentId()).forEach(user -> people.putIfAbsent(user.getId(), user));
        }
        if (me.getManager() != null) {
            people.putIfAbsent(me.getManager().getId(), me.getManager());
        }
        userRepository.findUserByManagerId(me.getId()).forEach(user -> people.putIfAbsent(user.getId(), user));
        return people.values().stream().filter(User::isAccountEnabled).toList();
    }

    private List<Occasion> topPerformers(UUID departmentId, LocalDate today) {
        var since = today.minusDays(TOP_PERFORMER_DAYS - 1L).atStartOfDay(businessClock.zone()).toInstant();
        List<Occasion> occasions = new ArrayList<>();
        for (PerformanceAward award : awardRepository.findRecent(departmentId, since)) {
            Integer number = award.getPeriod() == PerformancePeriod.YEARLY ? null : award.getPeriodNumber();
            String label = PerformanceAwardServiceImpl.label(award.getPeriod(), award.getPeriodYear(), number);
            for (PerformanceAwardEntry entry : award.getEntries()) {
                if (entry.getRank() <= TOP_PLACES) {
                    occasions.add(new Occasion(CelebrationOccasion.TOP_PERFORMER, "AWARD-" + award.getId(),
                            new CelebrationResponse.Person(entry.getUserId(), entry.getFullName(), entry.getAvatarUrl(),
                                    entry.getPositionName()),
                            entry.getRank(), null, label));
                }
            }
        }
        return occasions;
    }

    private static CelebrationResponse.Person person(User user) {
        return new CelebrationResponse.Person(user.getId(), user.getFullName(), user.getAvatarUrl(),
                user.getPosition() != null ? user.getPosition().getName() : null);
    }

    private Map<UUID, User> usersById(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(ids.stream().distinct().toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    private static CelebrationWishResponse toResponse(CelebrationWish wish, User sender) {
        return CelebrationWishResponse.builder()
                .id(wish.getId())
                .senderId(wish.getSenderId())
                .senderName(sender != null ? sender.getFullName() : "A teammate")
                .senderAvatarUrl(sender != null ? sender.getAvatarUrl() : null)
                .gift(wish.getGift())
                .message(wish.getMessage())
                .createdAt(wish.getCreatedAt())
                .build();
    }
}
