package org.flowengine.studio.application;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Studio 变量应用服务（文档 34 E9 / T19）
 * <p>
 * local 作用域不落库；仅 global / page。
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
@RequiredArgsConstructor
@Service
public class StudioVariableApplicationService {

    private final StudioVariableRepository studioVariableRepository;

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
        return studioVariableRepository.selectGlobalByProject(projectId);
    }

    public List<StudioVariable> listByPage(Long pageId) {
        if (pageId == null) {
            throw new ServiceException("页面ID不能为空");
        }
        return studioVariableRepository.selectByPageId(pageId);
    }

    /**
     * 批量提交变量变更。
     *
     * @return 本次 upsert 后的行
     */
    @Transactional(rollbackFor = Exception.class)
    public List<StudioVariable> batchSave(StudioVariableBatchRequest req) {
        if (req == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long projectId = parseRequiredId(req.getProjectId(), "项目ID");
        Long pageId = parseOptionalId(req.getPageId(), "页面ID");
        List<VariableGuard> upserts = normalizeUpserts(req);
        List<Long> deleteIds = parseIdList(req.getDeleteIds(), "删除变量ID");
        if (deleteIds.isEmpty() && upserts.isEmpty()) {
            return List.of();
        }

        String userId = LoginHelper.getUserIdStr();
        LocalDateTime now = LocalDateTime.now();

        if (!deleteIds.isEmpty()) {
            studioVariableRepository.deleteByIds(deleteIds);
        }

        List<StudioVariable> result = new ArrayList<>(upserts.size());
        for (VariableGuard item : upserts) {
            if (item.id == null) {
                result.add(insertOne(projectId, pageId, item, userId, now));
            } else {
                result.add(updateOne(item, userId));
            }
        }
        return result;
    }

    private StudioVariable insertOne(Long projectId, Long pageId, VariableGuard item,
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
        studioVariableRepository.insert(entity);
        return entity;
    }

    private StudioVariable updateOne(VariableGuard item, String userId) {
        StudioVariable exist = studioVariableRepository.selectById(item.id);
        if (exist == null) {
            throw new ServiceException("变量不存在或已被删除");
        }
        if (item.revision == null) {
            throw new ServiceException("缺少版本号，无法保存变量");
        }
        StudioVariable patch = new StudioVariable()
                .setId(item.id)
                .setRevision(item.revision)
                .setName(item.name)
                .setValue(item.value)
                .setValueType(item.valueType)
                .setSortNo(item.sortNo)
                .setUpdateBy(userId);
        int rows = studioVariableRepository.updateWithRevision(patch);
        if (rows == 0) {
            throw new ServiceException("该变量已被其他会话修改，请刷新后重试", CONFLICT);
        }
        exist.setName(item.name);
        exist.setValue(item.value);
        exist.setValueType(item.valueType);
        exist.setSortNo(item.sortNo);
        exist.setRevision(item.revision + 1);
        exist.setTempId(item.tempId);
        return exist;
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
