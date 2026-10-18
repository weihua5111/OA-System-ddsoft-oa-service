package org.flowengine.studio.application;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Studio 事件应用服务（文档 34 E9 / T19）
 * <p>
 * 读写模式：按页一次 SELECT；保存走 upserts + deleteIds 增量，改 1 条只写 1 行。
 * 写路径校验 page∈project 且非回收站，防跨页 IDOR。20260923-chenweihua
 *
 * @author chenweihua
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
        studioAccessGuard.assertProjectAccessible(page.getProjectId());
        return studioEventRepository.selectByPageId(pageId);
    }

    /**
     * 批量提交本页事件变更。
     *
     * @return 本次 upsert 后的行（含新 id / 新 revision / tempId），供前端回写
     */
    @Transactional(rollbackFor = Exception.class)
    public List<StudioEvent> batchSave(StudioEventBatchRequest req) {
        if (req == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long pageId = parseRequiredId(req.getPageId(), "页面ID");
        Long projectId = parseRequiredId(req.getProjectId(), "项目ID");
        assertPageInProject(pageId, projectId);
        // R2-F-21：页面属于项目之外，再经 StudioAccessGuard 校验当前用户对项目的归属
        studioAccessGuard.assertProjectAccessible(projectId);
        List<StudioEventUpsertGuard> upserts = normalizeUpserts(req);
        List<Long> deleteIds = parseIdList(req.getDeleteIds(), "删除事件ID");
        if (deleteIds.isEmpty() && upserts.isEmpty()) {
            return List.of();
        }

        String userId = LoginHelper.getUserIdStr();
        LocalDateTime now = LocalDateTime.now();

        // 一次拉齐 delete + update 涉及的行，避免 N+1。20260923-chenweihua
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

        List<StudioEvent> result = new ArrayList<>(upserts.size());
        for (StudioEventUpsertGuard item : upserts) {
            if (item.id == null) {
                result.add(insertOne(projectId, pageId, item, userId, now));
            } else {
                result.add(updateOne(projectId, pageId, item, userId, existingById.get(item.id)));
            }
        }
        return result;
    }

    /**
     * 页面必须属于请求中的 projectId，且不在回收站。20260923-chenweihua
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

    /** 删除前核对归属，禁止借 deleteIds 跨页软删。20260923-chenweihua */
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

    private StudioEvent insertOne(Long projectId, Long pageId, StudioEventUpsertGuard item,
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
        studioEventRepository.insert(entity);
        return entity;
    }

    private StudioEvent updateOne(Long projectId, Long pageId, StudioEventUpsertGuard item,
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
        StudioEvent patch = new StudioEvent()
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
        int rows = studioEventRepository.updateWithRevision(patch);
        if (rows == 0) {
            throw new ServiceException("该事件已被其他会话修改，请刷新后重试", CONFLICT);
        }
        exist.setNodeId(item.nodeId);
        exist.setScope(item.scope);
        exist.setTrigger(item.trigger);
        exist.setTriggerParam(item.triggerParam);
        exist.setActions(item.actions);
        exist.setSortNo(item.sortNo);
        exist.setEnabled(item.enabled);
        exist.setRevision(item.revision + 1);
        exist.setTempId(item.tempId);
        return exist;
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
