package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskAttachmentCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskAttachmentVO;

import java.util.List;

public interface OaTaskAttachmentService {

    List<OaTaskAttachmentVO> getAttachmentList(Long taskId);

    Long uploadAttachment(OaTaskAttachmentCreateDTO dto, Long userId, String userName);

    void deleteAttachment(Long id, Long taskId, Long userId);

    void batchDeleteAttachments(List<Long> ids, Long taskId, Long userId);

    String getDownloadUrl(Long id);
}
