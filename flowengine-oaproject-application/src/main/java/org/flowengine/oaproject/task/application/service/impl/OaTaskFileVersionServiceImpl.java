package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskFileVersionCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskFileVersionVO;
import org.flowengine.oaproject.task.application.service.OaTaskFileVersionService;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFileVersionPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFileVersionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 文件版本服务实现（B-P3-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskFileVersionServiceImpl implements OaTaskFileVersionService {

    private final CollabTaskFileVersionMapper versionMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskFileVersionServiceImpl(CollabTaskFileVersionMapper versionMapper,
                                        OaTaskLogService taskLogService) {
        this.versionMapper = versionMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long add(OaTaskFileVersionCreateDTO dto, Long userId) {
        if (dto.createTaskId() == null) {
            throw new MybatisPlusException("任务不能为空");
        }
        // 计算同任务同附件范围的下一版本号
        List<CollabTaskFileVersionPO> existing = versionMapper.selectList(
                Wrappers.<CollabTaskFileVersionPO>lambdaQuery()
                        .eq(CollabTaskFileVersionPO::getTaskId, dto.createTaskId())
                        .eq(dto.attachmentId() != null, CollabTaskFileVersionPO::getAttachmentId, dto.attachmentId()));
        int next = existing.stream().mapToInt(CollabTaskFileVersionPO::getVersionNo).max().orElse(0) + 1;

        CollabTaskFileVersionPO po = new CollabTaskFileVersionPO();
        po.setTaskId(dto.createTaskId());
        po.setAttachmentId(dto.attachmentId());
        po.setVersionNo(next);
        po.setFileName(dto.fileName());
        po.setFileUrl(dto.fileUrl());
        po.setFileSize(dto.fileSize());
        po.setFileType(dto.fileType());
        po.setHashCode(dto.contentHash());
        po.setUploadBy(userId);
        po.setUploadTime(LocalDateTime.now());
        versionMapper.insert(po);
        // 20261120-chenweihua 补操作日志：新增文件版本
        taskLogService.record(dto.createTaskId(), "fileversion", "新增文件版本", null,
                "V" + next + " " + dto.fileName(), userId, LoginHelper.getUsername());
        return po.getId();
    }

    @Override
    public List<OaTaskFileVersionVO> list(Long taskId, Long attachmentId) {
        return versionMapper.selectList(Wrappers.<CollabTaskFileVersionPO>lambdaQuery()
                        .eq(taskId != null, CollabTaskFileVersionPO::getTaskId, taskId)
                        .eq(attachmentId != null, CollabTaskFileVersionPO::getAttachmentId, attachmentId)
                        .orderByDesc(CollabTaskFileVersionPO::getVersionNo))
                .stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public OaTaskFileVersionVO latest(Long taskId, Long attachmentId) {
        List<OaTaskFileVersionVO> list = list(taskId, attachmentId);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public void delete(Long id) {
        // 20261120-chenweihua 先取文件名，删除成功后补操作日志（操作人取登录态）
        CollabTaskFileVersionPO po = versionMapper.selectById(id);
        versionMapper.deleteById(id);
        if (po != null) {
            taskLogService.record(po.getTaskId(), "fileversion", "删除文件版本", po.getFileName(), null,
                    LoginHelper.getUserId(), LoginHelper.getUsername());
        }
    }

    private OaTaskFileVersionVO toVO(CollabTaskFileVersionPO po) {
        return new OaTaskFileVersionVO(po.getId(), po.getTaskId(), po.getAttachmentId(),
                po.getVersionNo(), po.getFileName(), po.getFileUrl(), po.getFileSize(),
                po.getFileType(), po.getHashCode(), po.getUploadBy(), po.getUploadTime());
    }
}