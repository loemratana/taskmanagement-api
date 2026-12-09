package com.ratana.task_management_api.celebration.repository;

import com.ratana.task_management_api.celebration.entity.CelebrationWish;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CelebrationWishRepository extends JpaRepository<CelebrationWish, UUID> {

    /** Every wish for the given celebrations, newest first. */
    List<CelebrationWish> findByOccasionKeyInOrderByCreatedAtDesc(Collection<String> occasionKeys);

    /** Every wish sent to the person, in the pageable's order. */
    Page<CelebrationWish> findByRecipientId(UUID recipientId, Pageable pageable);

    boolean existsByOccasionKeyAndRecipientIdAndSenderId(String occasionKey, UUID recipientId, UUID senderId);
}
