package com.ratana.task_management_api.celebration.repository;

import com.ratana.task_management_api.celebration.entity.BirthdayAnnouncement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BirthdayAnnouncementRepository extends JpaRepository<BirthdayAnnouncement, UUID> {

    boolean existsByUserIdAndBirthdayYear(UUID userId, int birthdayYear);
}
