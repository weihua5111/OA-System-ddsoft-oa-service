package org.flowengine.studio.application;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Studio 变量应用服务（文档 34 E9 / T19）
 * <p>
 * local 作用域不落库；仅 global / page。
 * 写路径校验 project 存在；页面变量校验 page∈project 且非回收站。
 *
 */
@RequiredArgsConstructor
@Service
public class StudioVariableApplicationService {

    private final StudioVariableRepository studioVariableRepository;
    private final StudioProjectRepository studioProjectRepository;
    private final StudioPageRepository studioPageRepository;
    private final StudioAccessGuard studioAccessGuard;

    private static final String SCOPE_GLOBAL = "global";
    private static final String SCOPE_PAGE = "page";
    private static final Set<String> VALUE_TYPES = Set.of("text", "number", "boolean", "color");
    private static final int MAX_NAME = 64;
    private static final int MAX_VALUE_CHARS = 64 * 1024;
    private static final int CONFLICT = 409;

    public List<StudioVariable> listGlobal(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        // N2-02：读取项目全局变量前经 StudioAccessGuard 校验项目归属（非本人且非管理员拒绝，匿名登录入口预览由守卫白名单放行）
        studioAccessGuard.assertAccessible(projectId);
        return studioVariableRepository.selectGlobalByProject(projectId);
    }

    public List<StudioVariable> listByPage(Long pageId) {
        if (pageId == null) {
            throw new ServiceException("页面ID不能为空");
        }
        // N2-02：先定位页面，再经 StudioAccessGuard 校验项目归属，禁止借 pageId 枚举读取他人项目变量
        StudioPage page = studioPageRepository.selectById(pageId);
        if (page == null || "1".equals(page.getDelFlag()) || page.getDeletedAt() != null) {
            throw new ServiceException("页面不存在或已删除");
        }
        studioAccessGuard.assertAccessible(page.getProjectId());
        return studioVariableRepository.selectByPageId(pageId);
    }

    /**
     * 项目级批量读：一次返回项目下全部「页面级」变量，按 pageId 分组。
     * <p>
     * 编辑器打开项目时前端原先逐页调 {@code GET /studio/variable/page/{pageId}}，
     * 25 页就是 25 个请求（清单 A2）。这里一次查回、按页面分组。
     * <p>
     * 返回的 Map 键是 pageId 的字符串形式（雪花 ID 超出 JS 安全整数，必须按字符串给）；
     * 值是与 {@code GET /studio/variable/page/{pageId}} 同构的列表（按 sort_no / id 升序）。
     * 项目全局变量不在这里 —— 仍走 {@code GET /studio/variable/{projectId}}，口径不变。
     *
     * @param projectId 项目 ID
     * @return pageId（字符串） → 该页页面变量
     */
    public Map<String, List<StudioVariable>> listPageScopedByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        List<StudioVariable> rows = studioVariableRepository.selectPageScopedByProject(projectId);
        Map<String, List<StudioVariable>> byPage = new LinkedHashMap<>();
        for (StudioVariable row : rows) {
            if (row.getPageId() == null) {
                continue;
            }
            byPage.computeIfAbsent(String.valueOf(row.getPageId()), key -> new ArrayList<>()).add(row);
        }
        return byPage;
    }

    /**
     * 批量提交变量变更。
     *
     * @return 本次 upsert 后的行
     */
    @Transactional(rollbackFor = Exception.class)
    public List<StudioVariable> batchSave(StudioVariableBatchRequest req) {
        return batchSave(req, null, null, false);
    }

    /**
     * 显式身份批量提交变量变更（AI Action 审批通过后以申请人身份执行一次）。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<StudioVariable> batchSaveOwned(String tenantId, Long userId, boolean admin,
                                               StudioVariableBatchRequest req) {
        TenantIsolationGuard.requireTenantForRequest(tenantId,
                "StudioVariableApplicationService.batchSaveOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        return batchSave(req, userId, admin, true);
    }

    private List<StudioVariable> batchSave(StudioVariableBatchRequest req, Long actorId, Boolean admin,
                                           boolean owned) {
        if (req == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long projectId = parseRequiredId(req.getProjectId(), "项目ID");
        assertProjectExists(projectId);
        // N2-02：写/删变量前经 StudioAccessGuard 校验项目归属，禁止枚举 projectId 覆盖/删除他人变量
        if (owned) {
            studioAccessGuard.assertAccessibleOwned(projectId, actorId, admin);
        } else {
            studioAccessGuard.assertAccessible(projectId);
        }
        Long pageId = parseOptionalId(req.getPageId(), "页面ID");
        List<VariableGuard> upserts = normalizeUpserts(req);
        boolean needPage = pageId != null
                || upserts.stream().anyMatch(u -> SCOPE_PAGE.equals(u.scope));
        if (needPage) {
            if (pageId == null) {
                throw new ServiceException("页面变量必须指定 pageId");
            }
            assertPageInProject(pageId, projectId);
        }
        List<Long> deleteIds = parseIdList(req.getDeleteIds(), "删除变量ID");
        if (deleteIds.isEmpty() && upserts.isEmpty()) {
            return List.of();
        }

        String userId = owned ? String.valueOf(actorId) : LoginHelper.getUserIdStr();
        LocalDateTime now = LocalDateTime.now();

        List<Long> lookupIds = new ArrayList<>(deleteIds.size() + upserts.size());
        lookupIds.addAll(deleteIds);
        for (VariableGuard item : upserts) {
            if (item.id != null) {
                lookupIds.add(item.id);
            }
        }
        Map<Long, StudioVariable> existingById = loadByIds(lookupIds);

        if (!deleteIds.isEmpty()) {
            assertVariableIdsBelong(deleteIds, projectId, pageId, existingById);
            studioVariableRepository.deleteByIds(deleteIds);
        }

        List<StudioVariable> results = new ArrayList<>(upserts.size());
        List<StudioVariable> inserts = new ArrayList<>(upserts.size());
        List<StudioVariable> updates = new ArrayList<>(upserts.size());
        List<StudioVariable> updateTargets = new ArrayList<>(upserts.size());
        List<VariableGuard> updateItems = new ArrayList<>(upserts.size());
        for (VariableGuard item : upserts) {
            if (item.id == null) {
                StudioVariable created = newInsert(projectId, pageId, item, userId, now);
                inserts.add(created);
                results.add(created);
            } else {
                StudioVariable exist = existingById.get(item.id);
                StudioVariable patch = newUpdatePatch(projectId, pageId, item, userId, exist);
                updates.add(patch);
                updateTargets.add(exist);
                updateItems.add(item);
                results.add(exist);
            }
        }
        if (!inserts.isEmpty()) {
            studioVariableRepository.insertBatch(inserts);
        }
        if (!updates.isEmpty()) {
            if (studioVariableRepository.updateBatchWithRevision(updates) != updates.size()) {
                throw new ServiceException("该变量已被其他会话修改，请刷新后重试", CONFLICT);
            }
            for (int i = 0; i < updates.size(); i++) {
                StudioVariable exist = updateTargets.get(i);
                VariableGuard item = updateItems.get(i);
                exist.setName(item.name);
                exist.setValue(item.value);
                exist.setValueType(item.valueType);
                exist.setSortNo(item.sortNo);
                exist.setRevision(item.revision + 1);
                exist.setTempId(item.tempId);
            }
        }
        return results;
    }

    private void assertProjectExists(Long projectId) {
        // 只查 id / create_by 判存在，不再把 library_json 一起读回来
        Map<Long, String> owners = studioProjectRepository.selectOwnersByIds(List.of(projectId));
        if (!owners.containsKey(projectId)) {
            throw new ServiceException("项目不存在或已删除");
        }
    }

    private void assertPageInProject(Long pageId, Long projectId) {
        StudioPage page = studioPageRepository.selectById(pageId);
        if (page == null || "1".equals(page.getDelFlag()) || page.getDeletedAt() != null) {
            throw new ServiceException("页面不存在或已删除");
        }
        if (!projectId.equals(page.getProjectId())) {
            throw new ServiceException("页面不属于该项目");
        }
    }

    private Map<Long, StudioVariable> loadByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (distinct.isEmpty()) {
            return Map.of();
        }
        Map<Long, StudioVariable> map = new HashMap<>(distinct.size());
        for (StudioVariable row : studioVariableRepository.selectByIds(distinct)) {
            map.put(row.getId(), row);
        }
        return map;
    }

    private void assertVariableIdsBelong(List<Long> ids, Long projectId, Long pageId,
                                         Map<Long, StudioVariable> existingById) {
        for (Long id : ids) {
            StudioVariable exist = existingById.get(id);
            if (exist == null) {
                continue;
            }
            if (!projectId.equals(exist.getProjectId())) {
                throw new ServiceException("无权删除其他项目的变量");
            }
            if (SCOPE_PAGE.equals(exist.getScope())) {
                if (pageId == null || !pageId.equals(exist.getPageId())) {
                    throw new ServiceException("无权删除其他页面的变量");
                }
            }
        }
    }

    /** 构造待插入实体（不落库；主键由批量插入回写）。 */
    private StudioVariable newInsert(Long projectId, Long pageId, VariableGuard item,
                                     String userId, LocalDateTime now) {
        Long resolvedPageId = SCOPE_PAGE.equals(item.scope) ? pageId : null;
        if (SCOPE_PAGE.equals(item.scope) && resolvedPageId == null) {
            throw new ServiceException("页面变量必须指定 pageId");
        }
        StudioVariable entity = new StudioVariable()
                .setProjectId(projectId)
                .setPageId(resolvedPageId)
                .setScope(item.scope)
                .setName(item.name)
                .setValue(item.value)
                .setValueType(item.valueType)
                .setSortNo(item.sortNo)
                .setRevision(0)
                .setCreateBy(userId)
                .setCreateTime(now)
                .setUpdateBy(userId)
                .setUpdateTime(now)
                .setDelFlag("0");
        entity.setTempId(item.tempId);
        return entity;
    }

    /** 构造带乐观锁的更新补丁，并先做与逐条版一致的归属 / 版本号校验。 */
    private StudioVariable newUpdatePatch(Long projectId, Long pageId, VariableGuard item,
                                          String userId, StudioVariable exist) {
        if (exist == null) {
            throw new ServiceException("变量不存在或已被删除");
        }
        if (!projectId.equals(exist.getProjectId())) {
            throw new ServiceException("变量不属于当前项目");
        }
        if (SCOPE_PAGE.equals(exist.getScope())) {
            if (pageId == null || !pageId.equals(exist.getPageId())) {
                throw new ServiceException("变量不属于当前页面");
            }
        }
        if (item.revision == null) {
            throw new ServiceException("缺少版本号，无法保存变量");
        }
        return new StudioVariable()
                .setId(item.id)
                .setRevision(item.revision)
                .setName(item.name)
                .setValue(item.value)
                .setValueType(item.valueType)
                .setSortNo(item.sortNo)
                .setUpdateBy(userId);
    }

    private List<VariableGuard> normalizeUpserts(StudioVariableBatchRequest req) {
        List<StudioVariableBatchRequest.StudioVariableUpsertItem> raw =
                req.getUpserts() == null ? List.of() : req.getUpserts();
        List<VariableGuard> out = new ArrayList<>(raw.size());
        int index = 0;
        for (StudioVariableBatchRequest.StudioVariableUpsertItem item : raw) {
            if (item == null) {
                continue;
            }
            String scope = item.getScope() == null ? "" : item.getScope().trim();
            if (!SCOPE_GLOBAL.equals(scope) && !SCOPE_PAGE.equals(scope)) {
                throw new ServiceException("变量作用域只能是 global 或 page");
            }
            if (StringUtils.isBlank(item.getName())) {
                throw new ServiceException("变量名不能为空");
            }
            String name = item.getName().trim();
            if (name.length() > MAX_NAME) {
                throw new ServiceException("变量名不能超过 " + MAX_NAME + " 个字符");
            }
            String valueType = StringUtils.isBlank(item.getValueType()) ? "text" : item.getValueType().trim();
            if (!VALUE_TYPES.contains(valueType)) {
                throw new ServiceException("变量类型只能是 text / number / boolean / color");
            }
            String value = item.getValue();
            if (value != null && value.length() > MAX_VALUE_CHARS) {
                throw new ServiceException("变量值过大");
            }
            int sortNo = item.getSortNo() == null ? index : item.getSortNo();
            Long id = parseOptionalId(item.getId(), "变量ID");
            out.add(new VariableGuard(
                    id,
                    item.getTempId(),
                    scope,
                    name,
                    value,
                    valueType,
                    sortNo,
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

    private record VariableGuard(
            Long id,
            String tempId,
            String scope,
            String name,
            String value,
            String valueType,
            int sortNo,
            Integer revision
    ) {
    }
}
