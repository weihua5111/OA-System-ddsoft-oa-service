package org.flowengine.studio.application;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Studio 事件应用服务（文档 34 E9 / T19）
 * <p>
 * 读写模式：按页一次 SELECT；保存走 upserts + deleteIds 增量，改 1 条只写 1 行。
 * 写路径校验 page∈project 且非回收站，防跨页 IDOR。
 *
 */
@RequiredArgsConstructor
@Service
public class StudioEventApplicationService {

    private final StudioEventRepository studioEventRepository;
    private final StudioPageRepository studioPageRepository;
    private final StudioAccessGuard studioAccessGuard;

    private static final int MAX_ACTIONS_CHARS = 512 * 1024;
    private static final String SCOPE_PAGE = "page";
    private static final String SCOPE_COMPONENT = "component";

    /** HTTP 409：乐观锁冲突，前端应提示重载 */
    private static final int CONFLICT = 409;

    public List<StudioEvent> listByPage(Long pageId) {
        if (pageId == null) {
            throw new ServiceException("页面ID不能为空");
        }
        // R2-F-21：读取事件前经 StudioAccessGuard 校验项目归属（匿名登录入口预览由守卫白名单放行）
        StudioPage page = studioPageRepository.selectById(pageId);
        if (page == null || "1".equals(page.getDelFlag()) || page.getDeletedAt() != null) {
            throw new ServiceException("页面不存在或已删除");
        }
        studioAccessGuard.assertAccessible(page.getProjectId());
        return studioEventRepository.selectByPageId(pageId);
    }

    /**
     * 项目级批量读：一次返回项目内全部事件，按 pageId 分组。
     * <p>
     * 编辑器打开项目时前端原先逐页调 {@code GET /studio/event/{pageId}}，
     * 25 页就是 25 个请求（清单 A2）。这里一次查回、按页面分组，前端直接按下发的 Map 组装，
     * 不再需要串行等待。
     * <p>
     * 返回的 Map 键是 pageId 的字符串形式（雪花 ID 超出 JS 安全整数，必须按字符串给，
     * 否则前端拿到的键会丢精度）；值是与 {@code GET /studio/event/{pageId}} 完全同构的列表
     * （同样按 sort_no / id 升序）。没有事件的页面不会出现在 Map 里。
     *
     * @param projectId 项目 ID
     * @return pageId（字符串） → 该页全部事件
     */
    public Map<String, List<StudioEvent>> listByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        List<StudioEvent> rows = studioEventRepository.selectByProjectId(projectId);
        Map<String, List<StudioEvent>> byPage = new LinkedHashMap<>();
        for (StudioEvent row : rows) {
            if (row.getPageId() == null) {
                continue;
            }
            byPage.computeIfAbsent(String.valueOf(row.getPageId()), key -> new ArrayList<>()).add(row);
        }
        return byPage;
    }

    /**
     * 批量提交本页事件变更。
     *
     * @return 本次 upsert 后的行（含新 id / 新 revision / tempId），供前端回写
     */
    @Transactional(rollbackFor = Exception.class)
    public List<StudioEvent> batchSave(StudioEventBatchRequest req) {
        return batchSave(req, null, null, false);
    }

    /**
     * 显式身份批量提交本页事件变更（AI Action 审批通过后以申请人身份执行一次）。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<StudioEvent> batchSaveOwned(String tenantId, Long userId, boolean admin,
                                            StudioEventBatchRequest req) {
        TenantIsolationGuard.requireTenantForRequest(tenantId,
                "StudioEventApplicationService.batchSaveOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        return batchSave(req, userId, admin, true);
    }

    private List<StudioEvent> batchSave(StudioEventBatchRequest req, Long actorId, Boolean admin,
                                        boolean owned) {
        if (req == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long pageId = parseRequiredId(req.getPageId(), "页面ID");
        Long projectId = parseRequiredId(req.getProjectId(), "项目ID");
        assertPageInProject(pageId, projectId);
        // R2-F-21：页面属于项目之外，再经 StudioAccessGuard 校验当前用户对项目的归属
        if (owned) {
            studioAccessGuard.assertAccessibleOwned(projectId, actorId, admin);
        } else {
            studioAccessGuard.assertAccessible(projectId);
        }
        List<StudioEventUpsertGuard> upserts = normalizeUpserts(req);
        List<Long> deleteIds = parseIdList(req.getDeleteIds(), "删除事件ID");
        if (deleteIds.isEmpty() && upserts.isEmpty()) {
            return List.of();
        }

        String userId = owned ? String.valueOf(actorId) : LoginHelper.getUserIdStr();
        LocalDateTime now = LocalDateTime.now();

        // 一次拉齐 delete + update 涉及的行，避免 N+1。
        List<Long> lookupIds = new ArrayList<>(deleteIds.size() + upserts.size());
        lookupIds.addAll(deleteIds);
        for (StudioEventUpsertGuard item : upserts) {
            if (item.id != null) {
                lookupIds.add(item.id);
            }
        }
        Map<Long, StudioEvent> existingById = loadByIds(lookupIds);

        if (!deleteIds.isEmpty()) {
            assertEventIdsBelong(deleteIds, pageId, projectId, existingById);
            studioEventRepository.deleteByIds(deleteIds);
        }

        // 20261214（清单 D3）：原先前端一次保存 N 条事件就是 N 次 insert / N 次 update，
        // 现在拆成「批量插入 + 批量乐观锁更新」两批写，事务内往返次数与条数脱钩。
        List<StudioEvent> results = new ArrayList<>(upserts.size());
        List<StudioEvent> inserts = new ArrayList<>(upserts.size());
        List<StudioEvent> updates = new ArrayList<>(upserts.size());
        // 与 updates 一一对应：落库用的补丁实体 / 回给前端的已有行 / 原始校验后的入参
        List<StudioEvent> updateTargets = new ArrayList<>(upserts.size());
        List<StudioEventUpsertGuard> updateItems = new ArrayList<>(upserts.size());
        for (StudioEventUpsertGuard item : upserts) {
            if (item.id == null) {
                StudioEvent created = newInsert(projectId, pageId, item, userId, now);
                inserts.add(created);
                results.add(created);
            } else {
                StudioEvent exist = existingById.get(item.id);
                StudioEvent patch = newUpdatePatch(projectId, pageId, item, userId, exist);
                updates.add(patch);
                updateTargets.add(exist);
                updateItems.add(item);
                // 回给前端的就是已有行本身，成功后再把新值刷上去（与逐条版的返回口径一致）
                results.add(exist);
            }
        }
        if (!inserts.isEmpty()) {
            studioEventRepository.insertBatch(inserts);
        }
        if (!updates.isEmpty()) {
            if (studioEventRepository.updateBatchWithRevision(updates) != updates.size()) {
                // 与逐条版 rows==0 同一口径的冲突判定：有行没被推进 → 说明 revision 已过期
                throw new ServiceException("该事件已被其他会话修改，请刷新后重试", CONFLICT);
            }
            for (int i = 0; i < updates.size(); i++) {
                StudioEvent exist = updateTargets.get(i);
                StudioEventUpsertGuard item = updateItems.get(i);
                exist.setNodeId(item.nodeId);
                exist.setScope(item.scope);
                exist.setTrigger(item.trigger);
                exist.setTriggerParam(item.triggerParam);
                exist.setActions(item.actions);
                exist.setSortNo(item.sortNo);
                exist.setEnabled(item.enabled);
                exist.setRevision(item.revision + 1);
                exist.setTempId(item.tempId);
            }
        }
        return results;
    }

    /**
     * 页面必须属于请求中的 projectId，且不在回收站。
     */
    private void assertPageInProject(Long pageId, Long projectId) {
        StudioPage page = studioPageRepository.selectById(pageId);
        if (page == null || "1".equals(page.getDelFlag()) || page.getDeletedAt() != null) {
            throw new ServiceException("页面不存在或已删除");
        }
        if (!projectId.equals(page.getProjectId())) {
            throw new ServiceException("页面不属于该项目");
        }
    }

    private Map<Long, StudioEvent> loadByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (distinct.isEmpty()) {
            return Map.of();
        }
        Map<Long, StudioEvent> map = new HashMap<>(distinct.size());
        for (StudioEvent row : studioEventRepository.selectByIds(distinct)) {
            map.put(row.getId(), row);
        }
        return map;
    }

    /** 删除前核对归属，禁止借 deleteIds 跨页软删。 */
    private void assertEventIdsBelong(List<Long> ids, Long pageId, Long projectId,
                                      Map<Long, StudioEvent> existingById) {
        for (Long id : ids) {
            StudioEvent exist = existingById.get(id);
            if (exist == null) {
                continue;
            }
            if (!pageId.equals(exist.getPageId()) || !projectId.equals(exist.getProjectId())) {
                throw new ServiceException("无权删除其他页面的事件");
            }
        }
    }

    /** 构造待插入的实体（不落库；主键由批量插入回写）。 */
    private StudioEvent newInsert(Long projectId, Long pageId, StudioEventUpsertGuard item,
                                  String userId, LocalDateTime now) {
        StudioEvent entity = new StudioEvent()
                .setProjectId(projectId)
                .setPageId(pageId)
                .setNodeId(item.nodeId)
                .setScope(item.scope)
                .setTrigger(item.trigger)
                .setTriggerParam(item.triggerParam)
                .setActions(item.actions)
                .setSortNo(item.sortNo)
                .setEnabled(item.enabled)
                .setRevision(0)
                .setCreateBy(userId)
                .setCreateTime(now)
                .setUpdateBy(userId)
                .setUpdateTime(now)
                .setDelFlag("0");
        entity.setTempId(item.tempId);
        return entity;
    }

    /**
     * 构造带乐观锁的更新补丁，并先做与逐条版完全一致的校验。
     *
     * @return 待批量更新（WHERE id + revision）的补丁实体
     */
    private StudioEvent newUpdatePatch(Long projectId, Long pageId, StudioEventUpsertGuard item,
                                       String userId, StudioEvent exist) {
        if (exist == null) {
            throw new ServiceException("事件不存在或已被删除");
        }
        if (!pageId.equals(exist.getPageId()) || !projectId.equals(exist.getProjectId())) {
            throw new ServiceException("事件不属于当前页面");
        }
        if (item.revision == null) {
            throw new ServiceException("缺少版本号，无法保存事件");
        }
        return new StudioEvent()
                .setId(item.id)
                .setRevision(item.revision)
                .setNodeId(item.nodeId)
                .setScope(item.scope)
                .setTrigger(item.trigger)
                .setTriggerParam(item.triggerParam)
                .setActions(item.actions)
                .setSortNo(item.sortNo)
                .setEnabled(item.enabled)
                .setUpdateBy(userId);
    }

    private List<StudioEventUpsertGuard> normalizeUpserts(StudioEventBatchRequest req) {
        List<StudioEventBatchRequest.StudioEventUpsertItem> raw =
                req.getUpserts() == null ? List.of() : req.getUpserts();
        List<StudioEventUpsertGuard> out = new ArrayList<>(raw.size());
        int index = 0;
        for (StudioEventBatchRequest.StudioEventUpsertItem item : raw) {
            if (item == null) {
                continue;
            }
            if (StringUtils.isBlank(item.getTrigger())) {
                throw new ServiceException("第 " + (index + 1) + " 条事件缺少触发器");
            }
            if (item.getTrigger().length() > 32) {
                throw new ServiceException("触发器取值过长");
            }
            String scope = StringUtils.isBlank(item.getScope()) ? SCOPE_COMPONENT : item.getScope().trim();
            if (!SCOPE_PAGE.equals(scope) && !SCOPE_COMPONENT.equals(scope)) {
                throw new ServiceException("事件作用域只能是 page 或 component");
            }
            String nodeId = item.getNodeId() == null ? "" : item.getNodeId().trim();
            if (SCOPE_PAGE.equals(scope)) {
                nodeId = "";
            } else if (nodeId.isEmpty()) {
                throw new ServiceException("组件事件必须绑定 nodeId");
            }
            if (nodeId.length() > 64) {
                throw new ServiceException("nodeId 过长");
            }
            String actions = item.getActions();
            if (actions != null && actions.length() > MAX_ACTIONS_CHARS) {
                throw new ServiceException("动作链过大，请拆分事件后再保存");
            }
            String enabled = StringUtils.isBlank(item.getEnabled()) ? "1" : item.getEnabled().trim();
            if (!"0".equals(enabled) && !"1".equals(enabled)) {
                throw new ServiceException("enabled 只能是 0 或 1");
            }
            String triggerParam = item.getTriggerParam();
            if (triggerParam != null && triggerParam.length() > 64) {
                throw new ServiceException("triggerParam 过长");
            }
            int sortNo = item.getSortNo() == null ? index : item.getSortNo();
            Long id = parseOptionalId(item.getId(), "事件ID");
            out.add(new StudioEventUpsertGuard(
                    id,
                    item.getTempId(),
                    nodeId,
                    scope,
                    item.getTrigger().trim(),
                    triggerParam,
                    actions,
                    sortNo,
                    enabled,
                    item.getRevision()
            ));
            index++;
        }
        return out;
    }

    private static Long parseRequiredId(String raw, String label) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException(label + "不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(label + "格式错误");
        }
    }

    private static Long parseOptionalId(String raw, String label) {
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(label + "格式错误");
        }
    }

    private static List<Long> parseIdList(List<String> raw, String label) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<Long> out = new ArrayList<>(raw.size());
        for (String s : raw) {
            if (StringUtils.isBlank(s)) {
                continue;
            }
            try {
                out.add(Long.valueOf(s.trim()));
            } catch (NumberFormatException e) {
                throw new ServiceException(label + "格式错误");
            }
        }
        return out;
    }

    /** 校验后的 upsert 行（避免在循环里反复读 DTO） */
    private record StudioEventUpsertGuard(
            Long id,
            String tempId,
            String nodeId,
            String scope,
            String trigger,
            String triggerParam,
            String actions,
            int sortNo,
            String enabled,
            Integer revision
    ) {
    }
}
