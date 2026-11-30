package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.file.FileReferenceMarker;
import org.flowengine.common.core.utils.FileStorageUtils;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 多态附件应用服务（，契约 05 §20）
 * <p>
 * 改为磁盘文件链路（本部署无 OSS）。前端先走统一入口
 * {@code POST /admin/file_upload/direct}（type=oaproject）落盘拿到 fileHref，
 * 这里只登记并校验 fileHref（见《docs/ 两步法）：
 * 登记即调用 {@link FileReferenceMarker#markReferenced} 把文件从临时态转正，
 * 否则 72h 后被孤儿清理删除。下载由 PM 自己的端点受 requireView 保护后从磁盘读取，
 * 不复用 /admin/file_upload/download（那个按 fe_file_manager 归属校验，项目成员非上传者会 403）。
 * 50MB 上限防超大文件；projectId 从目标对象反查，删除仅本人或项目负责人。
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
    // 可选注入：文件登记转正端口，实现位于 filemanager-application；PM 不因此新增对 filemanager 的模块依赖
    private final ObjectProvider<FileReferenceMarker> fileReferenceMarker;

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
        // 磁盘化：以 fileHref 为真源，校验并归一（拒空/穿越/跨模块/非法年月），落库不带前导斜杠
        String fileHref = FileStorageUtils.requireValidHref(entity.getFileHref(), FileStorageUtils.MODULE_OAPROJECT);
        entity.setFileHref(fileHref);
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
        entity.setOssId(null); // 新链路不再写 OSS 主键
        entity.setUploaderId(LoginHelper.getUserId());
        entity.setUploaderName(LoginHelper.getNickName());
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        attachmentRepository.insert(entity);
        // 登记成功即把统一入口落盘的临时文件转正，避免被 72h 孤儿清理删除；非统一入口来源返回 0 属正常
        FileReferenceMarker marker = fileReferenceMarker.getIfAvailable();
        if (marker != null) {
            marker.markReferenced(fileHref);
        }
        activityRecorder.record(projectId, entity.getTargetType(), entity.getTargetId(), "attachment_add", null);
        return entity.getId();
    }

    /**
     * 下载前取附件并做可见性校验：存在且未删除 + 落库有 fileHref + 调用方可查看该项目。
     * 返回实体供 Controller 从磁盘读取字节。
     */
    public PmAttachment requireReadable(Long attachmentId) {
        PmAttachment a = attachmentRepository.selectById(attachmentId);
        if (a == null || "1".equals(a.getDelFlag())) {
            throw new ServiceException("附件不存在或已被删除", 404);
        }
        if (StringUtils.isBlank(a.getFileHref())) {
            throw new ServiceException("该附件无磁盘文件（历史数据），无法下载");
        }
        permission.requireView(a.getProjectId());
        return a;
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