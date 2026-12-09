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
import com.ratana.task_management_api.celebration.service.CelebrationService;
import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.common.exception.DuplicateResourceException;
import com.ratana.task_management_api.common.exception.ResourceNotFoundException;
import com.ratana.task_management_api.common.pagination.PageResponse;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    static final int MAX_PAGE_SIZE = 50;
    static final String BIRTHDAY_KEY_PREFIX = "BIRTHDAY-";
    static final String AWARD_KEY_PREFIX = "AWARD-";

    private final UserRepository userRepository;
    private final PerformanceAwardRepository awardRepository;
    private final CelebrationWishRepository wishRepository;
    private final BusinessClock businessClock;
    private final ApplicationEventPublisher events;
    private final CelebrationCircle circle;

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

        String message = request.message().trim();
        String reaction = StringUtils.hasText(request.reaction()) ? request.reaction().trim() : null;
        CelebrationWish wish = wishRepository.save(CelebrationWish.builder()
                .occasion(occasion.occasion())
                .occasionKey(occasion.key())
                .recipientId(request.recipientId())
                .senderId(sender.getId())
                .message(message)
                .reaction(reaction)
                .sticker(StringUtils.hasText(request.sticker()) ? request.sticker() : null)
                .createdAt(businessClock.now())
                .build());

        User senderUser = userRepository.findById(sender.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + sender.getId()));
        String title = occasion.occasion() == CelebrationOccasion.BIRTHDAY
                ? "🎂 " + senderUser.getFullName() + " wished you a happy birthday"
                : "🏆 " + senderUser.getFullName() + " congratulated you";
        String body = reaction != null ? reaction + " " + message : message;
        events.publishEvent(new CelebrationWishSentEvent(wish.getId(), request.recipientId(), sender.getId(), title, body));

        log.info("Celebration wish {} from {} to {} ({})", wish.getId(), sender.getId(), request.recipientId(), occasion.key());
        return toResponse(wish, senderUser);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReceivedWishResponse> receivedWishes(UserPrincipal viewer, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<CelebrationWish> wishes = wishRepository.findByRecipientId(viewer.getId(), pageRequest);
        Map<UUID, User> senders = usersById(wishes.getContent().stream().map(CelebrationWish::getSenderId).toList());
        Map<UUID, PerformanceAward> awards = awardsById(wishes.getContent());
        return PageResponse.from(wishes.map(wish -> received(wish, senders.get(wish.getSenderId()), awards)));
    }

    /** The awards the given wishes were for, with their entries, by id. */
    private Map<UUID, PerformanceAward> awardsById(List<CelebrationWish> wishes) {
        List<UUID> ids = wishes.stream()
                .filter(wish -> wish.getOccasion() == CelebrationOccasion.TOP_PERFORMER)
                .map(wish -> awardId(wish.getOccasionKey()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return awardRepository.findWithEntriesByIdIn(ids).stream()
                .collect(Collectors.toMap(PerformanceAward::getId, Function.identity()));
    }

    /** A received wish with what it was for: "Birthday 2026", or the award period and the person's place. */
    static ReceivedWishResponse received(CelebrationWish wish, User sender, Map<UUID, PerformanceAward> awards) {
        ReceivedWishResponse.ReceivedWishResponseBuilder response = ReceivedWishResponse.builder()
                .occasion(wish.getOccasion())
                .occasionKey(wish.getOccasionKey())
                .wish(toResponse(wish, sender));
        if (wish.getOccasion() == CelebrationOccasion.BIRTHDAY) {
            return response.occasionLabel("Birthday " + wish.getOccasionKey().substring(BIRTHDAY_KEY_PREFIX.length())).build();
        }
        PerformanceAward award = awards.get(awardId(wish.getOccasionKey()));
        if (award == null) {
            return response.occasionLabel("Top performer").build();
        }
        Integer number = award.getPeriod() == PerformancePeriod.YEARLY ? null : award.getPeriodNumber();
        Integer rank = award.getEntries().stream()
                .filter(entry -> entry.getUserId().equals(wish.getRecipientId()))
                .map(PerformanceAwardEntry::getRank)
                .findFirst()
                .orElse(null);
        return response.occasionLabel(PerformanceAwardServiceImpl.label(award.getPeriod(), award.getPeriodYear(), number))
                .rank(rank)
                .build();
    }

    /** The award id in "AWARD-<id>"; null for any other key. */
    static UUID awardId(String occasionKey) {
        if (occasionKey == null || !occasionKey.startsWith(AWARD_KEY_PREFIX)) {
            return null;
        }
        try {
            return UUID.fromString(occasionKey.substring(AWARD_KEY_PREFIX.length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Birthdays today among the viewer's people, then this week's top 3 of their and their managed departments. */
    List<Occasion> occasions(UserPrincipal viewer) {
        LocalDate today = businessClock.today();
        User me = userRepository.findById(viewer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + viewer.getId()));
        List<Occasion> occasions = new ArrayList<>();
        for (User person : circle.circleOf(me)) {
            if (BirthdayPrivacy.isBirthday(person.getDateOfBirth(), today)) {
                occasions.add(new Occasion(CelebrationOccasion.BIRTHDAY, BIRTHDAY_KEY_PREFIX + today.getYear(), person(person), null,
                        BirthdayPrivacy.age(person.getDateOfBirth(), today), null));
            }
        }
        occasions.addAll(topPerformers(circle.departmentsOf(me), today));
        return occasions;
    }

    private List<Occasion> topPerformers(Collection<UUID> departmentIds, LocalDate today) {
        if (departmentIds.isEmpty()) {
            return List.of();
        }
        var since = today.minusDays(TOP_PERFORMER_DAYS - 1L).atStartOfDay(businessClock.zone()).toInstant();
        List<Occasion> occasions = new ArrayList<>();
        for (PerformanceAward award : awardRepository.findRecent(departmentIds, since)) {
            Integer number = award.getPeriod() == PerformancePeriod.YEARLY ? null : award.getPeriodNumber();
            String label = PerformanceAwardServiceImpl.label(award.getPeriod(), award.getPeriodYear(), number);
            for (PerformanceAwardEntry entry : award.getEntries()) {
                if (entry.getRank() <= TOP_PLACES) {
                    occasions.add(new Occasion(CelebrationOccasion.TOP_PERFORMER, AWARD_KEY_PREFIX + award.getId(),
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
                .message(wish.getMessage())
                .reaction(wish.getReaction())
                .sticker(wish.getSticker())
                .createdAt(wish.getCreatedAt())
                .build();
    }
}
