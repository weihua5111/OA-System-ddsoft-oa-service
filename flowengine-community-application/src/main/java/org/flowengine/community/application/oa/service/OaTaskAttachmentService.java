package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import java.util.List;
import java.util.Map;

/**
 * OA任务附件服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskAttachmentService {

    IPage<Map<String, Object>> findAttachmentPage(String taskId, int pageNo, int pageSize);

    List<Map<String, Object>> findAttachmentList(String taskId);

    Map<String, Object> findAttachmentDetail(String id);

    String uploadAttachment(Map<String, Object> data, String userId, String userName);

    void batchUploadAttachments(List<Map<String, Object>> attachments, String userId, String userName);

    void deleteAttachment(String id, String taskId, String userId);

    void batchDeleteAttachments(List<String> ids, String taskId, String userId);

    int countAttachments(String taskId);
}
