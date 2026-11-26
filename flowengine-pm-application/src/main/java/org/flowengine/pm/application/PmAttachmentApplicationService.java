package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmAttachment;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmAttachmentRepository;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.flowengine.pm.domain.repository.PmDocumentRepository;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 多态附件应用服务（20261127-chenweihua，契约 05 §20）
 * <p>
 * 文件本体由前端直传 OSS，这里只登记 ossId；50MB 上限防超大文件拖垮预览与下载；
 * projectId 从目标对象反查，删除仅本人或项目负责人。
 */
@Service
@RequiredArgsConstructor
public class PmAttachmentApplicationService {

    private static final Set<String> TARGET_TYPES = Set.of("task", "risk", "issue", "change", "milestone", "document", "project");
    private static final long MAX_FILE_SIZE = 52428800L;

    private final PmAttachmentRepository attachmentRepository;
    private final PmTaskRepository taskRepository;
    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmChangeRepository changeRepository;
    private final PmMilestoneRepository milestoneRepository;
    private final PmDocumentRepository documentRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;

    public List<PmAttachment> list(String targetType, Long targetId) {
        Long projectId = resolveProjectId(targetType, targetId);
        permission.requireView(projectId);
        LambdaQueryWrapper<PmAttachment> w = new LambdaQueryWrapper<>();
        w.eq(PmAttachment::getTargetType, targetType);
        w.eq(PmAttachment::getTargetId, targetId);
        w.orderByDesc(PmAttachment::getCreateTime);
        return attachmentRepository.selectList(w);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmAttachment entity) {
        Long projectId = resolveProjectId(entity.getTargetType(), entity.getTargetId());
        if (entity.getProjectId() != null && !entity.getProjectId().equals(projectId)) {
            throw new ServiceException("projectId 与附件对象所属项目不一致");
        }
        entity.setProjectId(projectId);
        if (entity.getOssId() == null) {
            throw new ServiceException("ossId 不能为空，请先上传文件");
        }
        if (StringUtils.isBlank(entity.getFileName())) {
            throw new ServiceException("文件名不能为空");
        }
        if (entity.getFileSize() == null || entity.getFileSize() < 0) {
            throw new ServiceException("文件大小不合法");
        }
        if (entity.getFileSize() > MAX_FILE_SIZE) {
            throw new ServiceException("附件大小不能超过 50MB");
        }
        permission.requireWritable(projectId);
        permission.require(projectId, "attachment:add");
        entity.setUploaderId(LoginHelper.getUserId());
        entity.setUploaderName(LoginHelper.getNickName());
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        attachmentRepository.insert(entity);
        activityRecorder.record(projectId, entity.getTargetType(), entity.getTargetId(), "attachment_add", null);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的附件");
        }
        List<PmAttachment> attachments = attachmentRepository.selectByIds(ids);
        Long userId = LoginHelper.getUserId();
        for (PmAttachment a : attachments) {
            permission.requireWritable(a.getProjectId());
            if (!userId.equals(a.getUploaderId()) && !"owner".equals(permission.roleOf(a.getProjectId()))) {
                throw new ServiceException("仅本人或项目负责人可删除附件", 403);
            }
        }
        attachmentRepository.deleteByIds(ids);
        for (PmAttachment a : attachments) {
            activityRecorder.record(a.getProjectId(), a.getTargetType(), a.getTargetId(), "attachment_delete", null);
        }
    }

    /** 多态目标存在性校验并反查项目；对象不存在即业务异常 */
    private Long resolveProjectId(String targetType, Long targetId) {
        if (StringUtils.isBlank(targetType) || !TARGET_TYPES.contains(targetType)) {
            throw new ServiceException("对象类型只能是 task/risk/issue/change/milestone/document/project");
        }
        if (targetId == null) {
            throw new ServiceException("targetId 不能为空");
        }
        Long projectId = switch (targetType) {
            case "task" -> {
                PmTask t = taskRepository.selectById(targetId);
                yield t == null ? null : t.getProjectId();
            }
            case "risk" -> {
                PmRisk r = riskRepository.selectById(targetId);
                yield r == null ? null : r.getProjectId();
            }
            case "issue" -> {
                PmIssue i = issueRepository.selectById(targetId);
                yield i == null ? null : i.getProjectId();
            }
            case "change" -> {
                PmChange c = changeRepository.selectById(targetId);
                yield c == null ? null : c.getProjectId();
            }
            case "milestone" -> {
                PmMilestone m = milestoneRepository.selectById(targetId);
                yield m == null ? null : m.getProjectId();
            }
            case "document" -> {
                PmDocument d = documentRepository.selectById(targetId);
                yield d == null ? null : d.getProjectId();
            }
            case "project" -> permission.requireProject(targetId).getId();
            default -> null;
        };
        if (projectId == null) {
            throw new ServiceException("附件对象不存在或已被删除");
        }
        return projectId;
    }
}