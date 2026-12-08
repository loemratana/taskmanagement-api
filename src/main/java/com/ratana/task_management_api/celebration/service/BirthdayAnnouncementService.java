package com.ratana.task_management_api.celebration.service;

public interface BirthdayAnnouncementService {

    /**
     * Announces today's birthdays that weren't announced yet: the birthday person and everyone who
     * celebrates them get a notification. Safe to run more than once a day.
     *
     * @return how many birthdays were announced
     */
    int announceToday();
}
