package com.ratana.task_management_api.performance.service.impl;

import com.ratana.task_management_api.performance.service.PerformanceLeaderboardService;
import com.ratana.task_management_api.performance.service.PerformanceFactsLoader;
import com.ratana.task_management_api.performance.service.PerformanceScoreCalculator;
import com.ratana.task_management_api.performance.service.PerformanceScoreCalculator.Rating;
import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.common.exception.ResourceNotFoundException;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.organization.entity.Position;
import com.ratana.task_management_api.organization.repository.DepartmentRepository;
import com.ratana.task_management_api.report.ReportScope;
import com.ratana.task_management_api.report.ReportScopeResolver;
import com.ratana.task_management_api.report.dto.ReportFilter;
import com.ratana.task_management_api.user.specification.UserSpecifications;
import com.ratana.task_management_api.performance.config.PerformanceProperties;
import com.ratana.task_management_api.performance.dto.PerformanceLeaderboardResponse;
import com.ratana.task_management_api.performance.dto.PerformanceLeaderboardResponse.Entry;
import com.ratana.task_management_api.performance.enums.PerformancePeriod;
import com.ratana.task_management_api.performance.service.PerformanceScoreCalculator.MemberScore;
import com.ratana.task_management_api.performance.service.PerformanceScoreCalculator.TaskFacts;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class PerformanceLeaderboardServiceImpl implements PerformanceLeaderboardService {

    private final DepartmentRepository departmentRepository;
    private final ReportScopeResolver scopeResolver;
    private final UserRepository userRepository;
    private final PerformanceFactsLoader factsLoader;
    private final PerformanceScoreCalculator calculator;
    private final PerformanceProperties properties;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PerformanceLeaderboardResponse leaderboard(UUID departmentId, PerformancePeriod periodType, Integer year,
                                                      Integer number, Integer limit, UserPrincipal actor) {
        LocalDate today = today();
        UUID deptId = departmentId != null ? departmentId : actor != null ? actor.getDepartmentId() : null;
        if (deptId == null) {
            throw new BadRequestException("You don't belong to a department, so departmentId is required.");
        }
        Department department = departmentRepository.findById(deptId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + deptId));
        return build(department, null, resolvePeriod(periodType, year, number, today), today, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public PerformanceLeaderboardResponse leaderboard(ReportFilter filter, LocalDate from, LocalDate to, Integer limit,
                                                      UserPrincipal actor) {
        LocalDate today = today();
        YearMonth thisMonth = YearMonth.from(today);
        LocalDate start = from != null ? from : thisMonth.atDay(1);
        LocalDate end = to != null ? to : thisMonth.atEndOfMonth();
        if (start.isAfter(end)) {
            throw new BadRequestException("from must be on or before to.");
        }
        ReportScope scope = scopeResolver.resolve(actor, filter);
        return build(scope.department(), scope.position(), new Period(null, start, end), today, limit);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(properties.zone()));
    }

    /** {@code department} / {@code position}: null = not limited by it. */
    private PerformanceLeaderboardResponse build(Department department, Position position, Period period,
                                                 LocalDate today, Integer limit) {
        UUID deptId = department != null ? department.getId() : null;
        UUID positionId = position != null ? position.getId() : null;
        List<User> members = userRepository.findAll(UserSpecifications.inDepartment(deptId)
                .and(UserSpecifications.hasPosition(positionId))
                .and(UserSpecifications.accountEnabled())
                .and(UserSpecifications.fetchPosition()));
        Set<UUID> memberIds = members.stream().map(User::getId).collect(Collectors.toSet());
        Map<UUID, List<TaskFacts>> factsByMember = factsLoader.factsByPerson(memberIds, period.from(), period.to(), today);

        Map<UUID, MemberScore> scores = new HashMap<>();
        for (User member : members) {
            scores.put(member.getId(), calculator.score(factsByMember.getOrDefault(member.getId(), List.of()), today));
        }
        OptionalDouble average = scores.values().stream()
                .filter(score -> score.raw() != null)
                .mapToDouble(MemberScore::raw)
                .average();
        Double groupAverage = average.isPresent() ? average.getAsDouble() : null;

        List<Entry> entries = rank(members, scores);
        if (limit != null && limit > 0 && entries.size() > limit) {
            entries = entries.subList(0, limit);
        }

        log.debug("Leaderboard for department {} position {} {} {}..{}: {} member(s), average {}",
                deptId, positionId, period.type(), period.from(), period.to(), members.size(), groupAverage);
        return PerformanceLeaderboardResponse.builder()
                .departmentId(deptId)
                .departmentName(department != null ? department.getName() : null)
                .positionId(positionId)
                .positionName(position != null ? position.getName() : null)
                .period(period.type())
                .from(period.from())
                .to(period.to())
                .departmentAverage(PerformanceScoreCalculator.round(groupAverage))
                .minTasksForRating(properties.minTasksForRating())
                .weights(PerformanceLeaderboardResponse.Weights.builder()
                        .onTime(properties.onTimeWeight())
                        .quality(properties.qualityWeight())
                        .completion(properties.completionWeight())
                        .overdue(properties.overdueWeight())
                        .speed(properties.speedWeight())
                        .build())
                .entries(entries)
                .build();
    }

    static Period resolvePeriod(PerformancePeriod type, Integer year, Integer number, LocalDate today) {
        PerformancePeriod periodType = type != null ? type : PerformancePeriod.MONTHLY;
        int y = year != null ? year : today.getYear();
        if (periodType == PerformancePeriod.YEARLY) {
            return new Period(periodType, LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31));
        }
        if (periodType == PerformancePeriod.QUARTERLY) {
            int quarter = number != null ? number : (today.getMonthValue() - 1) / 3 + 1;
            if (quarter < 1 || quarter > 4) {
                throw new BadRequestException("quarter must be between 1 and 4.");
            }
            YearMonth first = YearMonth.of(y, (quarter - 1) * 3 + 1);
            return new Period(periodType, first.atDay(1), first.plusMonths(2).atEndOfMonth());
        }
        int month = number != null ? number : today.getMonthValue();
        if (month < 1 || month > 12) {
            throw new BadRequestException("month must be between 1 and 12.");
        }
        YearMonth yearMonth = YearMonth.of(y, month);
        return new Period(periodType, yearMonth.atDay(1), yearMonth.atEndOfMonth());
    }

    private List<Entry> rank(List<User> members, Map<UUID, MemberScore> scores) {
        record Row(User user, MemberScore score, Rating rating) {
            boolean rated() {
                return rating.rated();
            }
        }
        List<Row> rows = members.stream()
                .map(user -> {
                    MemberScore score = scores.get(user.getId());
                    return new Row(user, score, calculator.rate(score));
                })
                .sorted(Comparator.comparing(Row::rated).reversed()
                        .thenComparing(row -> row.rated() ? -row.rating().score() : 0.0)
                        .thenComparing(row -> -row.score().weightedCompleted())
                        .thenComparing(row -> row.score().onTimeRate() != null ? -row.score().onTimeRate() : 0.0)
                        .thenComparing(row -> row.user().getFullName(), Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();

        List<Entry> entries = new ArrayList<>();
        int rank = 0;
        for (Row row : rows) {
            MemberScore score = row.score();
            User user = row.user();
            entries.add(Entry.builder()
                    .rank(row.rated() ? ++rank : null)
                    .userId(user.getId())
                    .fullName(user.getFullName())
                    .avatarUrl(user.getAvatarUrl())
                    .positionName(user.getPosition() != null ? user.getPosition().getName() : null)
                    .rated(row.rated())
                    .score(row.rating().score())
                    .stars(row.rating().stars())
                    .rawScore(PerformanceScoreCalculator.round(score.raw()))
                    .counts(PerformanceLeaderboardResponse.Counts.builder()
                            .tasks(score.tasksCounted())
                            .completed(score.completed())
                            .onTime(score.onTime())
                            .late(score.late())
                            .rejections(score.rejections())
                            .overdue(score.overdue())
                            .build())
                    .components(PerformanceLeaderboardResponse.Components.builder()
                            .onTime(score.onTimeRate())
                            .quality(score.quality())
                            .completion(score.completionRate())
                            .overdue(score.overdueScore())
                            .speed(score.speed())
                            .build())
                    .build());
        }
        return entries;
    }
}
