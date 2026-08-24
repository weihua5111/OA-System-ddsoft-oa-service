package org.flowengine.community.application.oa.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaTaskAttachmentService;
import org.flowengine.community.domain.repository.oa.TaskAttachmentRepository;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * OA任务附件服务实现
 * <p>
 * 显式 bean 名 "communityOaTaskAttachmentServiceImpl" 是为了和
 * org.flowengine.oaproject.task.application.service.impl.OaTaskAttachmentServiceImpl
 * 区分开——两个 Impl 类同名，Spring 默认按类名生成 bean 名时会冲突。
 */
@Service("communityOaTaskAttachmentServiceImpl")
@RequiredArgsConstructor
public class OaTaskAttachmentServiceImpl implements OaTaskAttachmentService {

    private final TaskAttachmentRepository attachmentRepository;
    private final OaCacheService cacheService;

    @Override
    public IPage<Map<String, Object>> findAttachmentPage(String taskId, int pageNo, int pageSize) {
        return attachmentRepository.selectPageByTask(new Page<>(pageNo, pageSize), taskId);
    }

    @Override
    public List<Map<String, Object>> findAttachmentList(String taskId) {
        return attachmentRepository.selectListByTask(taskId);
    }

    @Override
    public Map<String, Object> findAttachmentDetail(String id) {
        return attachmentRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional
    public String uploadAttachment(Map<String, Object> data, String userId, String userName) {
        data.put("id", UUID.randomUUID().toString());
        data.put("uploadBy", userName);
        data.put("createBy", userId);
        data.put("createTime", LocalDateTime.now());
        data.put("delFlag", "0");

        attachmentRepository.insert(data);

        Object taskId = data.get("taskId");
        if (taskId != null) {
            cacheService.evictTaskDetailCache(taskId.toString());
        }
        return data.get("id").toString();
    }

    @Override
    @Transactional
    public void batchUploadAttachments(List<Map<String, Object>> attachments, String userId, String userName) {
        for (Map<String, Object> attachment : attachments) {
            uploadAttachment(attachment, userId, userName);
        }
    }

    @Override
    @Transactional
    public void deleteAttachment(String id, String taskId, String userId) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("delFlag", "1");
        data.put("updateBy", userId);
        data.put("updateTime", LocalDateTime.now());
        attachmentRepository.updateById(data);
        cacheService.evictTaskDetailCache(taskId);
    }

    @Override
    @Transactional
    public void batchDeleteAttachments(List<String> ids, String taskId, String userId) {
        for (String id : ids) {
            Map<String, Object> data = new HashMap<>();
            data.put("id", id);
            data.put("delFlag", "1");
            data.put("updateBy", userId);
            data.put("updateTime", LocalDateTime.now());
            attachmentRepository.updateById(data);
        }
        cacheService.evictTaskDetailCache(taskId);
    }

    @Override
    public int countAttachments(String taskId) {
        return attachmentRepository.countByTask(taskId);
    }
}
