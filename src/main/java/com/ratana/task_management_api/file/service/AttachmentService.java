package com.ratana.task_management_api.file.service;

import com.ratana.task_management_api.file.dto.response.AttachmentResponse;
import com.ratana.task_management_api.common.pagination.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Files attached to a task (separate from work submissions). Anyone who can view a task may
 * attach files to it, like commenting; the uploader or anyone who can update the task may
 * delete one. Objects live in private storage, so responses carry short-lived signed URLs.
 */
public interface AttachmentService {

    AttachmentResponse upload(UUID taskId, MultipartFile file);

    PageResponse<AttachmentResponse> listForTask(UUID taskId, Pageable pageable);

    String download(UUID attachmentId);

    void delete(UUID id);
}
