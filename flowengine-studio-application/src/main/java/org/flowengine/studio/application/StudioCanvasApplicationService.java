package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioFolderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Studio 画布应用服务（文档 17 N1）
 * <p>
 * <b>20261214 缓存失效口径</b>：写入口原先靠 Controller 上的
 * {@code @CacheEvict(allEntries = true)}，改一次画布就把<b>所有项目</b>的预览包缓存清空。
 * 现在与页面服务同一口径：Controller 不再承担缓存职责，由本类按「本次真正动过的 projectId」
 * 精准失效。这些写路径本来就已经把画布行读出来做归属校验了，项目 ID 是现成的，不额外查库。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class StudioCanvasApplicationService {

    private final StudioCanvasRepository studioCanvasRepository;
    private final StudioFolderRepository studioFolderRepository;
    /** 画布归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;
    /** 预览包缓存精准失效器（按项目失效，不再全清） */
    private final StudioPreviewCacheInvalidator previewCacheInvalidator;

    private static final int DEFAULT_WIDTH = 1440;
    private static final int DEFAULT_HEIGHT = 900;
    private static final String DEFAULT_NAME = "画布";

    public List<StudioCanvas> selectListByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        return studioCanvasRepository.selectListByProject(projectId);
    }

    /** 回收站列表（文档 17 N3 C8；G4-4 校验项目归属） */
    public List<StudioCanvas> selectTrashByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        return studioCanvasRepository.selectTrashByProject(projectId);
    }

    public StudioCanvas selectById(Long id) {
        StudioCanvas canvas = studioCanvasRepository.selectById(id);
        if (canvas == null || canvas.getDeletedAt() != null) {
            throw new ServiceException("画布不存在或已在回收站");
        }
        studioAccessGuard.assertAccessible(canvas.getProjectId());
        return canvas;
    }

    /**
     * 新建画布。sortOrder 未传时服务端取 max+1。
     * 4）：新建画布必须归属当前用户项目。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioCanvas entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(entity.getProjectId());
        if (StringUtils.isBlank(entity.getCanvasName())) {
            entity.setCanvasName(DEFAULT_NAME);
        }
        if (entity.getCanvasName().length() > 200) {
            throw new ServiceException("画布名称不能超过 200 个字符");
        }
        if (entity.getWidth() == null) {
            entity.setWidth(DEFAULT_WIDTH);
        }
        if (entity.getHeight() == null) {
            entity.setHeight(DEFAULT_HEIGHT);
        }
        if (entity.getSortOrder() == null) {
            Integer max = studioCanvasRepository.selectMaxSortOrder(entity.getProjectId());
            entity.setSortOrder(max == null ? 0 : max + 1);
        }
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        entity.setRevision(0);
        entity.setDeletedAt(null);
        studioCanvasRepository.insert(entity);
        // 新增画布改变项目结构，精准失效该项目预览包（不再全清所有项目）
        previewCacheInvalidator.evictProject(entity.getProjectId());
        return entity.getId();
    }

    /**
     * 更新画布元信息（名称 / 尺寸等），返回新 revision。
     */
    @Transactional(rollbackFor = Exception.class)
    public int update(StudioCanvas entity) {
        // 这里原作者刻意用 System.out.println，
        //    因为 logback-plus.xml 的 console appender 配了 <level>ERROR</level>，
        //    log.info/debug 在控制台不上屏。
        //    但 System.out 不受日志框架管控：不能按包调级别、不能落文件、
        //    不参与异步与脱敏，生产上等于把内部状态裸打到 stdout。
        //    现已改为 log.debug —— 调试时把 o.flowengine.studio 调成 DEBUG 即可看到，
        //    且会进 sys-console.log 文件，比 println 更可控。
        // 强制输出，便于在控制台直接确认画布保存（含画板背景）是否真的到达后端。
        log.debug("[StudioSave] 画布保存请求: canvasId=" + entity.getId()
                + ", revision=" + entity.getRevision()
                + ", canvasName=" + entity.getCanvasName()
                + ", background=" + entity.getBackground());
        if (entity.getId() == null) {
            log.debug("[StudioSave] 画布保存失败: 画布ID不能为空");
            throw new ServiceException("画布ID不能为空");
        }
        // 更新前校验画布归属
        StudioCanvas exist = studioCanvasRepository.selectById(entity.getId());
        if (exist == null || exist.getDeletedAt() != null) {
            log.debug("[StudioSave] 画布保存失败: 画布不存在或已在回收站, canvasId=" + entity.getId());
            throw new ServiceException("画布不存在或已在回收站");
        }
        try {
            studioAccessGuard.assertAccessible(exist.getProjectId());
        } catch (Exception e) {
            log.debug("[StudioSave] 画布保存失败: 项目权限校验不通过, canvasId=" + entity.getId()
                    + ", projectId=" + exist.getProjectId());
            throw e;
        }
        if (entity.getRevision() == null) {
            log.debug("[StudioSave] 画布保存失败: 缺少版本号, canvasId=" + entity.getId());
            throw new ServiceException("缺少版本号，无法保存");
        }
        if (StringUtils.isNotBlank(entity.getCanvasName()) && entity.getCanvasName().length() > 200) {
            log.debug("[StudioSave] 画布保存失败: 画布名称过长, canvasId=" + entity.getId()
                    + ", nameLength=" + entity.getCanvasName().length());
            throw new ServiceException("画布名称不能超过 200 个字符");
        }
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        int rows = studioCanvasRepository.updateWithRevision(entity);
        if (rows == 0) {
            log.debug("[StudioSave] 画布保存失败: 乐观锁冲突, canvasId=" + entity.getId()
                    + ", clientRevision=" + entity.getRevision() + ", dbRevision=" + exist.getRevision());
            throw new ServiceException("该画布已被其他会话修改，请刷新后重试");
        }
        log.debug("[StudioSave] 画布保存成功: canvasId=" + entity.getId()
                + ", newRevision=" + (entity.getRevision() + 1));
        // 保存后精准失效该项目的预览包（原先 Controller 上 allEntries 全清所有项目）
        previewCacheInvalidator.evictProject(exist.getProjectId());
        return entity.getRevision() + 1;
    }

    /**
     * 显式身份新建画布：供 AI Action 审批通过后以申请人身份执行一次。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioCanvas createOwned(String tenantId, Long userId, boolean admin, Long projectId,
                                    String canvasName, Integer width, Integer height, String background) {
        requireIdentity(tenantId, userId, "StudioCanvasApplicationService.createOwned");
        if (projectId == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        String name = StringUtils.isBlank(canvasName) ? DEFAULT_NAME : canvasName.trim();
        if (name.length() > 200) {
            throw new ServiceException("画布名称不能超过 200 个字符");
        }
        int w = width == null ? DEFAULT_WIDTH : width;
        int h = height == null ? DEFAULT_HEIGHT : height;
        if (w < 100 || w > 20000 || h < 100 || h > 20000) {
            throw new ServiceException("画布宽高必须在 100 到 20000 之间");
        }
        if (background != null && background.length() > 10000) {
            throw new ServiceException("画布背景不能超过 10000 个字符");
        }
        Integer max = studioCanvasRepository.selectMaxSortOrder(projectId);
        LocalDateTime now = LocalDateTime.now();
        String uid = String.valueOf(userId);
        StudioCanvas entity = new StudioCanvas()
                .setProjectId(projectId)
                .setCanvasName(name)
                .setSortOrder(max == null ? 0 : max + 1)
                .setWidth(w)
                .setHeight(h)
                .setBackground(background)
                .setCreateBy(uid)
                .setCreateTime(now)
                .setUpdateBy(uid)
                .setUpdateTime(now)
                .setDelFlag("0")
                .setRevision(0)
                .setDeletedAt(null);
        studioCanvasRepository.insert(entity);
        previewCacheInvalidator.evictProject(projectId);
        return entity;
    }

    /**
     * 显式身份更新画布元信息，返回新 revision。
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateOwned(String tenantId, Long userId, boolean admin, Long canvasId, Integer revision,
                           String canvasName, Integer width, Integer height, String background) {
        requireIdentity(tenantId, userId, "StudioCanvasApplicationService.updateOwned");
        if (canvasId == null) {
            throw new ServiceException("画布ID不能为空");
        }
        StudioCanvas exist = studioCanvasRepository.selectById(canvasId);
        if (exist == null || exist.getDeletedAt() != null) {
            throw new ServiceException("画布不存在或已在回收站");
        }
        studioAccessGuard.assertAccessibleOwned(exist.getProjectId(), userId, admin);
        if (revision == null) {
            throw new ServiceException("缺少版本号，无法保存");
        }
        if (canvasName != null && canvasName.trim().length() > 200) {
            throw new ServiceException("画布名称不能超过 200 个字符");
        }
        if ((width != null && (width < 100 || width > 20000))
                || (height != null && (height < 100 || height > 20000))) {
            throw new ServiceException("画布宽高必须在 100 到 20000 之间");
        }
        if (background != null && background.length() > 10000) {
            throw new ServiceException("画布背景不能超过 10000 个字符");
        }
        StudioCanvas patch = new StudioCanvas()
                .setId(canvasId)
                .setRevision(revision)
                .setCanvasName(canvasName == null ? null : canvasName.trim())
                .setWidth(width)
                .setHeight(height)
                .setBackground(background)
                .setUpdateBy(String.valueOf(userId));
        if (studioCanvasRepository.updateWithRevision(patch) == 0) {
            throw new ServiceException("该画布已被其他会话修改，请刷新后重试");
        }
        previewCacheInvalidator.evictProject(exist.getProjectId());
        return revision + 1;
    }

    /**
     * 显式身份批量调整画布排序；先全量校验归属再写入，避免部分成功。
     */
    @Transactional(rollbackFor = Exception.class)
    public int sortOwned(String tenantId, Long userId, boolean admin, List<Map<String, Object>> orders) {
        requireIdentity(tenantId, userId, "StudioCanvasApplicationService.sortOwned");
        if (orders == null || orders.isEmpty()) {
            throw new ServiceException("请提供画布排序");
        }
        Map<Long, Integer> parsed = new LinkedHashMap<>();
        for (Map<String, Object> item : orders) {
            if (item == null) {
                throw new ServiceException("画布排序项不能为空");
            }
            Long id = parseLong(item.get("id"), "画布ID");
            Integer order = parseInt(item.get("sortOrder"), "排序号");
            parsed.put(id, order);
        }
        Map<Long, StudioCanvas> canvases = new LinkedHashMap<>();
        Set<Long> projects = new LinkedHashSet<>();
        for (Long id : parsed.keySet()) {
            StudioCanvas canvas = studioCanvasRepository.selectById(id);
            if (canvas == null || canvas.getDeletedAt() != null) {
                throw new ServiceException("画布不存在或已在回收站：" + id);
            }
            studioAccessGuard.assertAccessibleOwned(canvas.getProjectId(), userId, admin);
            canvases.put(id, canvas);
            projects.add(canvas.getProjectId());
        }
        int updated = 0;
        for (Map.Entry<Long, Integer> entry : parsed.entrySet()) {
            updated += studioCanvasRepository.updateSortOrder(entry.getKey(), entry.getValue());
        }
        evictProjects(projects);
        return updated;
    }

    /**
     * 显式身份批量移入回收站：每个项目至少保留一张活跃画布。
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteOwned(String tenantId, Long userId, boolean admin, List<Long> ids) {
        requireIdentity(tenantId, userId, "StudioCanvasApplicationService.deleteOwned");
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的画布");
        }
        List<Long> distinct = ids.stream().distinct().toList();
        List<StudioCanvas> canvases = studioCanvasRepository.selectByIds(distinct);
        if (canvases == null || canvases.size() != distinct.size()) {
            throw new ServiceException("部分画布不存在或已被删除");
        }
        Map<Long, Integer> deletePerProject = new HashMap<>();
        for (StudioCanvas canvas : canvases) {
            if (canvas == null || canvas.getProjectId() == null || canvas.getDeletedAt() != null) {
                throw new ServiceException("画布不存在或已在回收站");
            }
            studioAccessGuard.assertAccessibleOwned(canvas.getProjectId(), userId, admin);
            deletePerProject.merge(canvas.getProjectId(), 1, Integer::sum);
        }
        for (Map.Entry<Long, Integer> entry : deletePerProject.entrySet()) {
            if (studioCanvasRepository.countActiveByProject(entry.getKey()) - entry.getValue() < 1) {
                throw new ServiceException("至少保留一张画布，无法全部移入回收站");
            }
        }
        studioCanvasRepository.softDeleteByIds(distinct);
        evictProjects(deletePerProject.keySet());
        return distinct.size();
    }

    private static void requireIdentity(String tenantId, Long userId, String action) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, action);
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    private static Long parseLong(Object value, String field) {
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (RuntimeException e) {
            throw new ServiceException(field + " 格式不正确");
        }
    }

    private static Integer parseInt(Object value, String field) {
        try {
            return Integer.valueOf(String.valueOf(value));
        } catch (RuntimeException e) {
            throw new ServiceException(field + " 格式不正确");
        }
    }

    /**
     * 项目下活跃画布的最大修订号（preview-bundle ETag 校验用）。
     * 画布保存（含尺寸）只递增画布 revision，ETag 原只含项目与页面
     * revision，改画布尺寸会被 304 缓存命中旧内容，故 ETag 需叠加画布最大修订号。
     */
    public int selectMaxCanvasRevision(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        Integer maxRevision = studioCanvasRepository.selectMaxRevisionByProject(projectId);
        return maxRevision == null ? 0 : maxRevision;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateSortOrders(List<Map<String, Object>> orders) {
        if (orders == null || orders.isEmpty()) {
            return;
        }
        // 排序影响预览顺序：按本次真正动过的项目精准失效（跨项目混排时每个项目各失效一次）
        Set<Long> touchedProjects = new LinkedHashSet<>();
        for (Map<String, Object> item : orders) {
            Object idObj = item.get("id");
            Object orderObj = item.get("sortOrder");
            if (idObj == null || orderObj == null) {
                continue;
            }
            Long id;
            Integer sortOrder;
            try {
                id = Long.valueOf(String.valueOf(idObj));
                sortOrder = Integer.valueOf(String.valueOf(orderObj));
            } catch (NumberFormatException e) {
                log.warn("[StudioCanvas] 跳过非法排序参数: {}", item);
                continue;
            }
            // 排序也是写操作，逐条校验归属
            StudioCanvas c = studioCanvasRepository.selectById(id);
            if (c == null) {
                continue;
            }
            studioAccessGuard.assertAccessible(c.getProjectId());
            studioCanvasRepository.updateSortOrder(id, sortOrder);
            touchedProjects.add(c.getProjectId());
        }
        evictProjects(touchedProjects);
    }

    /**
     * 软进回收站（N3）；项目至少保留一张活跃画布。
     * <p>
     * 5）：原实现用「首条画布的 projectId」承担整批画布的门禁与归属判断，
     * 跨项目混删时门禁计数会算错 —— 批量删除 A 项目的画布却拿 B 项目的活跃数做基准，
     * 可导致 A 项目画布被清空、或 B 项目因 B 的计数被误伤而报错。
     * 改为按 selectByIds 分组，每个项目独立执行「活跃数 - 本组删除数 ≥ 1」门禁与归属校验。
     */
    @Transactional(rollbackFor = Exception.class)
    public void softDeleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的画布");
        }
        List<StudioCanvas> canvases = studioCanvasRepository.selectByIds(ids);
        if (canvases.size() != ids.stream().distinct().count()) {
            throw new ServiceException("部分画布不存在或已被删除");
        }
        Map<Long, Integer> deletePerProject = new java.util.HashMap<>();
        for (StudioCanvas canvas : canvases) {
            if (canvas.getProjectId() == null || canvas.getDeletedAt() != null) {
                throw new ServiceException("画布不存在或已在回收站");
            }
            // 逐项目校验归属，含批量列表里的每一个
            studioAccessGuard.assertAccessible(canvas.getProjectId());
            deletePerProject.merge(canvas.getProjectId(), 1, Integer::sum);
        }
        for (Map.Entry<Long, Integer> entry : deletePerProject.entrySet()) {
            int active = studioCanvasRepository.countActiveByProject(entry.getKey());
            if (active - entry.getValue() < 1) {
                throw new ServiceException("至少保留一张画布，无法全部移入回收站");
            }
        }
        studioCanvasRepository.softDeleteByIds(ids);
        // 移入回收站改变项目结构：按本次真正动过的项目精准失效（canvases 已按项目分组过，直接复用）
        evictProjects(deletePerProject.keySet());
    }

    /** 从回收站恢复（G4-4 校验画布归属） */
    @Transactional(rollbackFor = Exception.class)
    public void restoreByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要恢复的画布");
        }
        studioAccessGuard.assertEntitiesAccessible(ids, id -> {
            StudioCanvas c = studioCanvasRepository.selectById(id);
            return c == null ? null : c.getProjectId();
        }, "画布");
        // 先把项目 ID 取出来再恢复：恢复后行仍可查，但这里统一按「操作前快照」收集，
        // 与 purge（操作后可能查不到）保持同一口径。selectByIds 含回收站，一次批量查，无 N+1。
        Set<Long> touchedProjects = collectProjectIds(ids);
        int rows = studioCanvasRepository.restoreByIds(ids);
        if (rows == 0) {
            throw new ServiceException("没有可恢复的画布");
        }
        evictProjects(touchedProjects);
    }

    /** 回收站彻底删除（逻辑删 del_flag；G4-4 校验画布归属） */
    @Transactional(rollbackFor = Exception.class)
    public void purgeByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要彻底删除的画布");
        }
        studioAccessGuard.assertEntitiesAccessible(ids, id -> {
            StudioCanvas c = studioCanvasRepository.selectById(id);
            return c == null ? null : c.getProjectId();
        }, "画布");
        // 彻底删除后行就查不到了，项目 ID 必须在删除前收集
        Set<Long> touchedProjects = collectProjectIds(ids);
        int rows = studioCanvasRepository.purgeByIds(ids);
        if (rows == 0) {
            throw new ServiceException("没有可彻底删除的画布");
        }
        evictProjects(touchedProjects);
    }

    /** 批量取这些画布所属的项目 ID（去重）。selectByIds 含回收站，一次查完。 */
    private Set<Long> collectProjectIds(List<Long> ids) {
        Set<Long> projectIds = new LinkedHashSet<>();
        for (StudioCanvas canvas : studioCanvasRepository.selectByIds(ids)) {
            if (canvas.getProjectId() != null) {
                projectIds.add(canvas.getProjectId());
            }
        }
        return projectIds;
    }

    /** 逐个项目精准失效预览包缓存；空集合直接返回。 */
    private void evictProjects(Set<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return;
        }
        for (Long projectId : projectIds) {
            previewCacheInvalidator.evictProject(projectId);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return;
        }
        studioCanvasRepository.deleteByProjectId(projectId);
    }

    /**
     * 画布移入/移出文件夹（folderId=null 回根）。文档 17 C9。
     */
    @Transactional(rollbackFor = Exception.class)
    public void assignFolder(Long canvasId, Long folderId) {
        if (canvasId == null) {
            throw new ServiceException("画布ID不能为空");
        }
        StudioCanvas canvas = studioCanvasRepository.selectById(canvasId);
        if (canvas == null || canvas.getDeletedAt() != null) {
            throw new ServiceException("画布不存在或已在回收站");
        }
        // 移夹同样校验画布归属
        studioAccessGuard.assertAccessible(canvas.getProjectId());
        if (folderId != null) {
            StudioFolder folder = studioFolderRepository.selectById(folderId);
            if (folder == null) {
                throw new ServiceException("文件夹不存在");
            }
            if (!folder.getProjectId().equals(canvas.getProjectId())) {
                throw new ServiceException("文件夹与画布不在同一项目");
            }
        }
        int rows = studioCanvasRepository.updateFolderId(canvasId, folderId);
        if (rows == 0) {
            throw new ServiceException("更新画布文件夹失败");
        }
        // 画布归属文件夹变化影响预览结构，精准失效该项目预览包
        previewCacheInvalidator.evictProject(canvas.getProjectId());
    }
}
