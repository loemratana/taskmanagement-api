package com.ratana.task_management_api.notification.service;

import com.ratana.task_management_api.notification.dto.request.DeviceRegistrationRequest;

import java.util.UUID;

public interface UserDeviceService {

    void registerDevice(UUID userId, DeviceRegistrationRequest request);

    void deactivateDevice(UUID userId, String token);
}
