package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmRecycleRecorder;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmDocDir;
import org.flowengine.pm.domain.model.entity.PmDocVersion;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmDocDirRepository;
import org.flowengine.pm.domain.repository.PmDocVersionRepository;
import org.flowengine.pm.domain.repository.PmDocumentRepository;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 文档库应用服务（20261127-chenweihua，契约 05 §18）
 * <p>
 * 文件本体由前端直传 /resource/oss/upload，这里只登记 ossId 与版本链；
 * 目录 ≤5 层在内存整树校验（项目内目录量小，一次取回避免逐层查库）；
 * readonly_role 是目录级额外写限制，浏览仍按项目可见性。
 */
@Service
@RequiredArgsConstructor
public class PmDocApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;
    private static final int MAX_DIR_DEPTH = 5;
    private static final Set<String> DOC_TYPES = Set.of("general", "deliverable");
    private static final Set<String> ACCEPT_STATUSES = Set.of("accepted", "rejected");

    private final PmDocDirRepository dirRepository;
    private final PmDocumentRepository documentRepository;
    private final PmDocVersionRepository docVersionRepository;
    private final PmTaskRepository taskRepository;
    private final PmMilestoneRepository milestoneRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmRecycleRecorder recycleRecorder;
    private final PmNoticeSender noticeSender;

    // ==================== 目录 ====================

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> dirTree(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("projectId 不能为空");
        }
        permission.requireView(projectId);
        List<PmDocDir> dirs = dirRepository.selectByProjectId(projectId);
        dirs.sort(Comparator.comparing((PmDocDir d) -> d.getSortNo() == null ? 0 : d.getSortNo())
                .thenComparing(PmDocDir::getCreateTime, Comparator.nullsFirst(Comparator.naturalOrder())));
        Map<Long, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (PmDocDir d : dirs) {
            Map<String, Object> n = new LinkedHashMap<>();
            n.put("id", String.valueOf(d.getId()));
            n.put("projectId", String.valueOf(d.getProjectId()));
            n.put("parentId", d.getParentId() == null ? null : String.valueOf(d.getParentId()));
            n.put("name", d.getName());
            n.put("sortNo", d.getSortNo());
            n.put("readonlyRole", d.getReadonlyRole());
            n.put("children", new ArrayList<Map<String, Object>>());
            nodes.put(d.getId(), n);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (PmDocDir d : dirs) {
            Map<String, Object> node = nodes.get(d.getId());
            Map<String, Object> parent = d.getParentId() == null ? null : nodes.get(d.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                ((List<Map<String, Object>>) parent.get("children")).add(node);
            }
        }
        return roots;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insertDir(PmDocDir entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("projectId 不能为空");
        }
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("目录名称不能为空");
        }
        if (entity.getName().length() > 100) {
            throw new ServiceException("目录名称最多 100 个字符");
        }
        permission.requireWritable(entity.getProjectId());
        permission.require(entity.getProjectId(), "doc:manage");
        if (entity.getParentId() != null) {
            Map<Long, PmDocDir> byId = projectDirs(entity.getProjectId());
            if (!byId.containsKey(entity.getParentId())) {
                throw new ServiceException("上级目录不存在或不属于该项目");
            }
            if (depthOf(entity.getParentId(), byId) + 1 > MAX_DIR_DEPTH) {
                throw new ServiceException("目录层级最多 " + MAX_DIR_DEPTH + " 层");
            }
        }
        if (StringUtils.isNotBlank(entity.getReadonlyRole()) && entity.getReadonlyRole().length() > 32) {
            throw new ServiceException("只读角色编码最多 32 个字符");
        }
        entity.setSortNo(entity.getSortNo() == null ? 0 : entity.getSortNo());
        entity.setReadonlyRole(StringUtils.isBlank(entity.getReadonlyRole()) ? null : entity.getReadonlyRole());
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        dirRepository.insert(entity);
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        diffs.add(PmActivityRecorder.diff("dirName", null, entity.getName()));
        activityRecorder.record(entity.getProjectId(), "project", entity.getProjectId(), "dir_create", diffs);
        return entity.getId();
    }

    /** PUT 整体更新：parentId=null 移回根、readonlyRole 空串清除，故走显式写 NULL 的结构更新 */
    @Transactional(rollbackFor = Exception.class)
    public void updateDir(PmDocDir entity) {
        if (entity.getId() == null) {
            throw new ServiceException("ID不能为空");
        }
        PmDocDir existing = dirRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("目录不存在或已被删除");
        }
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("目录名称不能为空");
        }
        if (entity.getName().length() > 100) {
            throw new ServiceException("目录名称最多 100 个字符");
        }
        Long projectId = existing.getProjectId();
        permission.requireWritable(projectId);
        permission.require(projectId, "doc:manage");
        String readonlyRole = StringUtils.isBlank(entity.getReadonlyRole()) ? null : entity.getReadonlyRole();
        if (readonlyRole != null && readonlyRole.length() > 32) {
            throw new ServiceException("只读角色编码最多 32 个字符");
        }
        Long newParentId = entity.getParentId();
        if (newParentId != null) {
            List<PmDocDir> all = dirRepository.selectByProjectId(projectId);
            Map<Long, PmDocDir> byId = all.stream().collect(Collectors.toMap(PmDocDir::getId, Function.identity()));
            if (!byId.containsKey(newParentId)) {
                throw new ServiceException("上级目录不存在或不属于该项目");
            }
            Set<Long> subtree = subtreeIds(existing.getId(), all);
            if (subtree.contains(newParentId)) {
                throw new ServiceException("不能移动到自身或其子目录下");
            }
            // 移动后整棵子树仍不得超深
            int baseDepth = depthOf(existing.getId(), byId);
            int height = 0;
            for (Long sid : subtree) {
                height = Math.max(height, depthOf(sid, byId) - baseDepth);
            }
            if (depthOf(newParentId, byId) + 1 + height > MAX_DIR_DEPTH) {
                throw new ServiceException("目录层级最多 " + MAX_DIR_DEPTH + " 层");
            }
        }
        Integer sortNo = entity.getSortNo() == null ? existing.getSortNo() : entity.getSortNo();
        dirRepository.updateStructure(existing.getId(), newParentId, entity.getName(), sortNo, readonlyRole,
                LoginHelper.getUserIdStr());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(), entity.getName());
        PmActivityRecorder.addIfChanged(diffs, "parentId", existing.getParentId(), newParentId);
        PmActivityRecorder.addIfChanged(diffs, "readonlyRole", existing.getReadonlyRole(), readonlyRole);
        activityRecorder.record(projectId, "project", projectId, "dir_update", diffs);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteDir(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的目录");
        }
        List<PmDocDir> dirs = dirRepository.selectByIds(ids);
        for (PmDocDir dir : dirs) {
            permission.requireWritable(dir.getProjectId());
            permission.require(dir.getProjectId(), "doc:manage");
        }
        LambdaQueryWrapper<PmDocDir> cw = new LambdaQueryWrapper<>();
        cw.in(PmDocDir::getParentId, ids);
        if (dirRepository.selectCount(cw) > 0) {
            throw new ServiceException("目录下存在子目录，请先清空后再删除");
        }
        LambdaQueryWrapper<PmDocument> dw = new LambdaQueryWrapper<>();
        dw.in(PmDocument::getDirId, ids);
        if (documentRepository.selectCount(dw) > 0) {
            throw new ServiceException("目录下存在文档，请先清空后再删除");
        }
        dirRepository.deleteByIds(ids);
        for (PmDocDir dir : dirs) {
            List<Map<String, Object>> diffs = activityRecorder.newDiffs();
            diffs.add(PmActivityRecorder.diff("dirName", dir.getName(), null));
            activityRecorder.record(dir.getProjectId(), "project", dir.getProjectId(), "dir_delete", diffs);
        }
    }

    // ==================== 文档 ====================

    public IPage<PmDocument> page(Integer pageNum, Integer pageSize, Long projectId, Long dirId) {
        if (projectId == null) {
            throw new ServiceException("projectId 不能为空");
        }
        permission.requireView(projectId);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<PmDocument> w = new LambdaQueryWrapper<>();
        w.eq(PmDocument::getProjectId, projectId);
        w.eq(dirId != null, PmDocument::getDirId, dirId);
        w.orderByDesc(PmDocument::getCreateTime);
        return documentRepository.selectPage(new Page<>(pn, ps), w);
    }

    /** 详情含版本链：旧版本保留 ossId 可下载 */
    public Map<String, Object> get(Long id) {
        PmDocument doc = requireDoc(id);
        permission.requireView(doc.getProjectId());
        LambdaQueryWrapper<PmDocVersion> w = new LambdaQueryWrapper<>();
        w.eq(PmDocVersion::getDocumentId, id);
        w.orderByAsc(PmDocVersion::getVersionNo);
        List<Map<String, Object>> versions = new ArrayList<>();
        for (PmDocVersion v : docVersionRepository.selectList(w)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(v.getId()));
            m.put("versionNo", v.getVersionNo());
            m.put("ossId", v.getOssId() == null ? null : String.valueOf(v.getOssId()));
            m.put("fileName", v.getFileName());
            m.put("fileSize", v.getFileSize());
            m.put("uploaderId", v.getUploaderId() == null ? null : String.valueOf(v.getUploaderId()));
            m.put("uploaderName", v.getUploaderName());
            m.put("remark", v.getRemark());
            m.put("createTime", v.getCreateTime());
            versions.add(m);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("doc", doc);
        result.put("versions", versions);
        return result;
    }

    /** 登记已上传 OSS 的文件：current_version=1 并同步写 v1 版本行 */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmDocument entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("projectId 不能为空");
        }
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("文档名称不能为空");
        }
        if (entity.getName().length() > 200) {
            throw new ServiceException("文档名称最多 200 个字符");
        }
        if (entity.getOssId() == null) {
            throw new ServiceException("ossId 不能为空，请先上传文件");
        }
        if (StringUtils.isBlank(entity.getFileName())) {
            throw new ServiceException("文件名不能为空");
        }
        if (entity.getFileSize() == null || entity.getFileSize() < 0) {
            throw new ServiceException("文件大小不合法");
        }
        permission.requireWritable(entity.getProjectId());
        permission.require(entity.getProjectId(), "doc:add");
        checkDirWritable(entity.getProjectId(), entity.getDirId());
        String docType = StringUtils.isBlank(entity.getDocType()) ? "general" : entity.getDocType();
        if (!DOC_TYPES.contains(docType)) {
            throw new ServiceException("文档类型只能是 general/deliverable");
        }
        checkTaskRef(entity.getProjectId(), entity.getTaskId());
        checkMilestoneRef(entity.getProjectId(), entity.getMilestoneId());
        entity.setDocType(docType);
        entity.setCurrentVersion(1);
        entity.setAcceptanceStatus("pending");
        // 验收人只由 accept 操作写入，登记入参忽略
        entity.setAcceptorId(null);
        entity.setUploaderId(LoginHelper.getUserId());
        entity.setUploaderName(LoginHelper.getNickName());
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        documentRepository.insert(entity);
        insertVersionRow(entity.getId(), 1, entity.getOssId(), entity.getFileName(), entity.getFileSize(), "初始版本");
        activityRecorder.record(entity.getProjectId(), "document", entity.getId(), "create", null);
        return entity.getId();
    }

    /** 新版本：current_version+1 + 版本行，旧版本行保留可下载 */
    @Transactional(rollbackFor = Exception.class)
    public Integer newVersion(Long id, PmDocVersion input) {
        PmDocument doc = requireDoc(id);
        permission.requireWritable(doc.getProjectId());
        permission.require(doc.getProjectId(), "doc:add");
        checkDirWritable(doc.getProjectId(), doc.getDirId());
        if (input == null || input.getOssId() == null) {
            throw new ServiceException("ossId 不能为空，请先上传文件");
        }
        if (StringUtils.isBlank(input.getFileName())) {
            throw new ServiceException("文件名不能为空");
        }
        if (input.getFileSize() == null || input.getFileSize() < 0) {
            throw new ServiceException("文件大小不合法");
        }
        if (input.getRemark() != null && input.getRemark().length() > 500) {
            throw new ServiceException("版本说明最多 500 个字符");
        }
        int next = (doc.getCurrentVersion() == null ? 1 : doc.getCurrentVersion()) + 1;
        PmDocument patch = new PmDocument();
        patch.setId(doc.getId());
        patch.setCurrentVersion(next);
        patch.setOssId(input.getOssId());
        patch.setFileName(input.getFileName());
        patch.setFileSize(input.getFileSize());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = documentRepository.updateWithVersion(patch, doc.getVersion());
        if (rows == 0) {
            throw new ServiceException("文档已被其他人修改，请刷新后重试", 409);
        }
        insertVersionRow(doc.getId(), next, input.getOssId(), input.getFileName(), input.getFileSize(), input.getRemark());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "currentVersion", doc.getCurrentVersion(), next);
        activityRecorder.record(doc.getProjectId(), "document", doc.getId(), "new_version", diffs);
        return next;
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmDocument entity) {
        PmDocument existing = requireDoc(entity.getId());
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "doc:add");
        // 移出原目录也是对原目录的写，两侧都要过只读角色校验
        checkDirWritable(existing.getProjectId(), existing.getDirId());
        if (entity.getDirId() != null && !entity.getDirId().equals(existing.getDirId())) {
            checkDirWritable(existing.getProjectId(), entity.getDirId());
        }
        if (entity.getName() != null && entity.getName().length() > 200) {
            throw new ServiceException("文档名称最多 200 个字符");
        }
        if (entity.getDocType() != null && !DOC_TYPES.contains(entity.getDocType())) {
            throw new ServiceException("文档类型只能是 general/deliverable");
        }
        if (entity.getTaskId() != null) {
            checkTaskRef(existing.getProjectId(), entity.getTaskId());
        }
        if (entity.getMilestoneId() != null) {
            checkMilestoneRef(existing.getProjectId(), entity.getMilestoneId());
        }
        PmDocument patch = new PmDocument();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setDirId(entity.getDirId());
        patch.setDocType(entity.getDocType());
        patch.setTaskId(entity.getTaskId());
        patch.setMilestoneId(entity.getMilestoneId());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = documentRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "文档已被其他人修改，请刷新后重试" : "文档不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(),
                entity.getName() != null ? entity.getName() : existing.getName());
        PmActivityRecorder.addIfChanged(diffs, "dirId", existing.getDirId(),
                entity.getDirId() != null ? entity.getDirId() : existing.getDirId());
        PmActivityRecorder.addIfChanged(diffs, "docType", existing.getDocType(),
                entity.getDocType() != null ? entity.getDocType() : existing.getDocType());
        activityRecorder.record(existing.getProjectId(), "document", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    /** 交付物验收：acceptor 记当前用户，结果通知上传者 */
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long id, String status) {
        PmDocument doc = requireDoc(id);
        if (!"deliverable".equals(doc.getDocType())) {
            throw new ServiceException("仅交付物文档可验收");
        }
        if (!ACCEPT_STATUSES.contains(status)) {
            throw new ServiceException("验收结果只能是 accepted/rejected");
        }
        permission.requireWritable(doc.getProjectId());
        permission.require(doc.getProjectId(), "doc:add");
        PmDocument patch = new PmDocument();
        patch.setId(doc.getId());
        patch.setAcceptanceStatus(status);
        patch.setAcceptorId(LoginHelper.getUserId());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = documentRepository.updateWithVersion(patch, doc.getVersion());
        if (rows == 0) {
            throw new ServiceException("文档已被其他人修改，请刷新后重试", 409);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "acceptanceStatus", doc.getAcceptanceStatus(), status);
        activityRecorder.record(doc.getProjectId(), "document", doc.getId(), "accept", diffs);
        if (doc.getUploaderId() != null && !doc.getUploaderId().equals(LoginHelper.getUserId())) {
            noticeSender.send(doc.getUploaderId(), doc.getProjectId(), "doc_accept", "交付物验收通知",
                    doc.getName() + ("accepted".equals(status) ? " 验收通过" : " 验收驳回"), "document", doc.getId());
        }
    }

    /** 逻辑删文档，版本行同删（文件本体在 OSS 不动） */
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的文档");
        }
        List<PmDocument> docs = documentRepository.selectByIds(ids);
        for (PmDocument doc : docs) {
            permission.requireWritable(doc.getProjectId());
            permission.require(doc.getProjectId(), "doc:add");
            checkDirWritable(doc.getProjectId(), doc.getDirId());
        }
        documentRepository.deleteByIds(ids);
        LambdaQueryWrapper<PmDocVersion> vw = new LambdaQueryWrapper<>();
        vw.in(PmDocVersion::getDocumentId, ids);
        List<PmDocVersion> versions = docVersionRepository.selectList(vw);
        List<Long> versionIds = versions.stream().map(PmDocVersion::getId).toList();
        if (!versionIds.isEmpty()) {
            docVersionRepository.deleteByIds(versionIds);
        }
        Map<Long, List<Long>> versionsByDoc = versions.stream()
                .collect(Collectors.groupingBy(PmDocVersion::getDocumentId,
                        Collectors.mapping(PmDocVersion::getId, Collectors.toList())));
        for (PmDocument doc : docs) {
            // 版本行与文档同批次，恢复时一并回 del_flag=0
            Map<String, List<Long>> cascade = new LinkedHashMap<>();
            cascade.put("pm_document", List.of(doc.getId()));
            List<Long> docVersions = versionsByDoc.get(doc.getId());
            if (docVersions != null && !docVersions.isEmpty()) {
                cascade.put("pm_doc_version", docVersions);
            }
            recycleRecorder.record(doc.getProjectId(), "document", doc.getId(), doc.getName(), cascade);
            activityRecorder.record(doc.getProjectId(), "document", doc.getId(), "delete", null);
        }
    }

    // ==================== 私有 ====================

    private PmDocument requireDoc(Long id) {
        PmDocument doc = documentRepository.selectById(id);
        if (doc == null) {
            throw new ServiceException("文档不存在或已被删除");
        }
        return doc;
    }

    /** 目录只读角色：设了 readonly_role 的目录，文档仅该角色 + owner/admin 可写 */
    private void checkDirWritable(Long projectId, Long dirId) {
        if (dirId == null) {
            return;
        }
        PmDocDir dir = dirRepository.selectById(dirId);
        if (dir == null || !projectId.equals(dir.getProjectId())) {
            throw new ServiceException("目录不存在或不属于该项目");
        }
        if (StringUtils.isNotBlank(dir.getReadonlyRole())) {
            String role = permission.roleOf(projectId);
            if (!dir.getReadonlyRole().equals(role) && !"owner".equals(role) && !"admin".equals(role)) {
                throw new ServiceException("该目录设置了只读角色，仅 " + dir.getReadonlyRole() + " 角色及负责人/管理员可写", 403);
            }
        }
    }

    private void checkTaskRef(Long projectId, Long taskId) {
        if (taskId == null) {
            return;
        }
        PmTask task = taskRepository.selectById(taskId);
        if (task == null || !projectId.equals(task.getProjectId())) {
            throw new ServiceException("关联任务不存在或不属于该项目");
        }
    }

    private void checkMilestoneRef(Long projectId, Long milestoneId) {
        if (milestoneId == null) {
            return;
        }
        PmMilestone milestone = milestoneRepository.selectById(milestoneId);
        if (milestone == null || !projectId.equals(milestone.getProjectId())) {
            throw new ServiceException("关联里程碑不存在或不属于该项目");
        }
    }

    private void insertVersionRow(Long documentId, int versionNo, Long ossId, String fileName, Long fileSize, String remark) {
        PmDocVersion v = new PmDocVersion();
        v.setDocumentId(documentId);
        v.setVersionNo(versionNo);
        v.setOssId(ossId);
        v.setFileName(fileName);
        v.setFileSize(fileSize);
        v.setUploaderId(LoginHelper.getUserId());
        v.setUploaderName(LoginHelper.getNickName());
        v.setRemark(remark);
        v.setTenantId(LoginHelper.getTenantId());
        v.setCreateBy(LoginHelper.getUserIdStr());
        v.setCreateTime(LocalDateTime.now());
        v.setDelFlag("0");
        docVersionRepository.insert(v);
    }

    private Map<Long, PmDocDir> projectDirs(Long projectId) {
        return dirRepository.selectByProjectId(projectId).stream()
                .collect(Collectors.toMap(PmDocDir::getId, Function.identity()));
    }

    /** 根深度记 1；数据应无环，步数上限兜底防脏数据死循环 */
    private int depthOf(Long dirId, Map<Long, PmDocDir> byId) {
        int depth = 0;
        Long cur = dirId;
        while (cur != null && depth <= byId.size()) {
            depth++;
            PmDocDir d = byId.get(cur);
            cur = d == null ? null : d.getParentId();
        }
        return depth;
    }

    private Set<Long> subtreeIds(Long rootId, List<PmDocDir> dirs) {
        Map<Long, List<Long>> children = new HashMap<>();
        for (PmDocDir d : dirs) {
            if (d.getParentId() != null) {
                children.computeIfAbsent(d.getParentId(), k -> new ArrayList<>()).add(d.getId());
            }
        }
        Set<Long> out = new LinkedHashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(rootId);
        while (!stack.isEmpty()) {
            Long cur = stack.pop();
            if (out.add(cur)) {
                for (Long child : children.getOrDefault(cur, List.of())) {
                    stack.push(child);
                }
            }
        }
        return out;
    }
}