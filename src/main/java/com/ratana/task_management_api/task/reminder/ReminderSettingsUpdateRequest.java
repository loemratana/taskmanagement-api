package com.ratana.task_management_api.task.reminder;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;
import java.util.List;

/**
 * Partial update — a null field is left unchanged. To clear/replace the reminder
 * times, pass the full desired list; it is not merged item-by-item.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReminderSettingsUpdateRequest {

    private Boolean enabled;
    private String timezone;
    private List<LocalTime> reminderTimes;
}
