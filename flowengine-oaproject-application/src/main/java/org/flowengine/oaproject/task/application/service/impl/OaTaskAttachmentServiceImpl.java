package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskAttachmentCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskAttachmentVO;
import org.flowengine.oaproject.task.application.service.OaTaskAttachmentService;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAttachmentPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAttachmentMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 任务附件服务实现（补齐空壳桩，真实持久化到 collab_task_attachment）。
 *
 * <p>真实文件落盘复用项目 file/file-library 能力；本服务负责保存任务与文件的
 * 映射记录、查询列表与生成下载地址。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service("oaProjectTaskAttachmentServiceImpl")
public class OaTaskAttachmentServiceImpl implements OaTaskAttachmentService {

    private final CollabTaskAttachmentMapper attachmentMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskAttachmentServiceImpl(CollabTaskAttachmentMapper attachmentMapper,
                                       OaTaskLogService taskLogService) {
        this.attachmentMapper = attachmentMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    public List<OaTaskAttachmentVO> getAttachmentList(Long taskId) {
        return attachmentMapper.selectList(new LambdaQueryWrapper<CollabTaskAttachmentPO>()
                        .eq(CollabTaskAttachmentPO::getTaskId, taskId)
                        .orderByDesc(CollabTaskAttachmentPO::getCreateTime))
                .stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public Long uploadAttachment(OaTaskAttachmentCreateDTO dto, Long userId, String userName) {
        CollabTaskAttachmentPO po = new CollabTaskAttachmentPO();
        po.setTaskId(dto.taskId());
        po.setFileName(dto.fileName());
        po.setFileUrl(dto.fileUrl());
        // 真实文件注册走 file/file-library，此处留空字段，仅以 URL 承载
        po.setFileSize(0L);
        po.setPermission("download");
        po.setUploadBy(userId);
        po.setUploadByName(userName);
        attachmentMapper.insert(po);
        // 20261120-chenweihua 补操作日志：上传附件
        taskLogService.record(dto.taskId(), "attachment", "上传附件", null, dto.fileName(), userId, userName);
        return po.getId();
    }

    @Override
    public void deleteAttachment(Long id, Long taskId, Long userId) {
        attachmentMapper.deleteById(id);
        // 20261120-chenweihua 补操作日志：删除附件
        taskLogService.record(taskId, "attachment", "删除附件", null, null, userId, LoginHelper.getUsername());
    }

    @Override
    public void batchDeleteAttachments(List<Long> ids, Long taskId, Long userId) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        attachmentMapper.deleteBatchIds(ids);
        // 20261120-chenweihua 补操作日志：删除附件（批量）
        taskLogService.record(taskId, "attachment", "删除附件", null, ids.size() + "个",
                userId, LoginHelper.getUsername());
    }

    @Override
    public String getDownloadUrl(Long id) {
        CollabTaskAttachmentPO po = attachmentMapper.selectById(id);
        return po == null ? "" : po.getFileUrl() == null ? "" : po.getFileUrl();
    }

    private OaTaskAttachmentVO toVO(CollabTaskAttachmentPO po) {
        return new OaTaskAttachmentVO(po.getId(), po.getFileName(), po.getFileUrl());
    }
}