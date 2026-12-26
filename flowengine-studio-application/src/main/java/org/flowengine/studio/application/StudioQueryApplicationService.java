package org.flowengine.studio.application;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioComponent;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.flowengine.studio.domain.repository.StudioAssetRepository;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioComponentRepository;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioTemplateRepository;
import org.flowengine.studio.domain.repository.StudioTokenCollectionRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.flowengine.studio.domain.repository.StudioVersionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Studio AI 只读查询应用服务。
 * <p>
 * 统一承接 AI Action 的只读能力：显式租户 + 申请人身份校验、项目成员权限口径、
 * 列表条数上限与领域仓储访问。Action 网关与能力处理器不得再直接查询 studio_* 表。
 */
@RequiredArgsConstructor
@Service
public class StudioQueryApplicationService {

    private static final int MAX_LIST_LIMIT = 30;
    private static final Comparator<LocalDateTime> TIME_DESC =
            Comparator.nullsLast(Comparator.reverseOrder());
    private static final Comparator<Long> ID_DESC =
            Comparator.nullsLast(Comparator.reverseOrder());

    private final StudioProjectRepository studioProjectRepository;
    private final StudioCanvasRepository studioCanvasRepository;
    private final StudioPageRepository studioPageRepository;
    private final StudioComponentRepository studioComponentRepository;
    private final StudioAssetRepository studioAssetRepository;
    private final StudioVersionRepository studioVersionRepository;
    private final StudioTemplateRepository studioTemplateRepository;
    private final StudioTokenCollectionRepository studioTokenCollectionRepository;
    private final StudioVariableRepository studioVariableRepository;
    private final StudioEventRepository studioEventRepository;
    private final StudioAccessGuard studioAccessGuard;

    /** 当前用户创建或参与的项目列表（关键字模糊匹配，最多 limit 条）。 */
    public List<StudioProject> listProjects(String tenantId, Long userId, String keyword, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listProjects");
        return studioProjectRepository.selectAccessibleList(keyword, userId, clampLimit(limit));
    }

    /** 项目详情：先校验项目存在且申请人可访问（创建人/成员/管理员）。 */
    public StudioProject getProjectDetail(String tenantId, Long userId, boolean admin, Long projectId) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.getProjectDetail");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        StudioProject project = studioProjectRepository.selectById(projectId);
        if (project == null) {
            throw new ServiceException("设计项目不存在或已被删除");
        }
        return project;
    }

    /** 项目下画布列表（不含回收站，按 sortOrder）。 */
    public List<StudioCanvas> listCanvases(String tenantId, Long userId, boolean admin, Long projectId, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listCanvases");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        return limit(studioCanvasRepository.selectListByProject(projectId), limit);
    }

    /** 项目下组件详情，校验组件所属项目访问权限。 */
    public StudioComponent getComponentDetail(String tenantId, Long userId, boolean admin, Long componentId) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.getComponentDetail");
        if (componentId == null) {
            throw new ServiceException("组件ID不能为空");
        }
        StudioComponent component = studioComponentRepository.selectById(componentId);
        if (component == null) {
            throw new ServiceException("组件不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(component.getProjectId(), userId, admin);
        return component;
    }

    /** 项目下页面列表（不含 content 大字段）。 */
    public List<StudioPage> listPages(String tenantId, Long userId, boolean admin, Long projectId, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listPages");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        return limit(studioPageRepository.selectListByProject(projectId), limit);
    }

    /** 页面详情：校验项目归属，并拒绝 pageId 与 projectId 不匹配的越权读取。 */
    public StudioPage getPageDetail(String tenantId, Long userId, boolean admin, Long projectId, Long pageId) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.getPageDetail");
        requireProjectId(projectId);
        if (pageId == null) {
            throw new ServiceException("页面ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        StudioPage page = studioPageRepository.selectById(pageId);
        if (page == null || !projectId.equals(page.getProjectId())) {
            throw new ServiceException("页面不存在或无权访问：" + pageId);
        }
        return page;
    }

    /** 项目下组件定义列表。 */
    public List<StudioComponent> listComponents(String tenantId, Long userId, boolean admin, Long projectId,
                                                int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listComponents");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        return sortedLimited(studioComponentRepository.selectListByProject(projectId), limit,
                Comparator.comparing(StudioComponent::getUpdateTime, TIME_DESC)
                        .thenComparing(StudioComponent::getId, ID_DESC));
    }

    /** 项目下素材列表。 */
    public List<StudioAsset> listAssets(String tenantId, Long userId, boolean admin, Long projectId, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listAssets");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        return sortedLimited(studioAssetRepository.selectListByProject(projectId, null), limit,
                Comparator.comparing(StudioAsset::getCreateTime, TIME_DESC)
                        .thenComparing(StudioAsset::getId, ID_DESC));
    }

    /** 项目下版本列表（仓储已裁剪 snapshot 大字段）。 */
    public List<StudioVersion> listVersions(String tenantId, Long userId, boolean admin, Long projectId, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listVersions");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        return sortedLimited(studioVersionRepository.selectListByProject(projectId), limit,
                Comparator.comparing(StudioVersion::getCreateTime, TIME_DESC)
                        .thenComparing(StudioVersion::getId, ID_DESC));
    }

    /** 本地模板列表（租户级，按创建时间倒序）。 */
    public List<StudioTemplate> listTemplates(String tenantId, Long userId, String scope, String keyword, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listTemplates");
        String normalizedScope = scope == null ? null : scope.trim();
        if (normalizedScope != null && !normalizedScope.isEmpty()
                && !"page".equals(normalizedScope) && !"component".equals(normalizedScope)) {
            throw new ServiceException("模板范围只能是 page 或 component");
        }
        String normalizedKeyword = keyword == null ? null : keyword.trim();
        return sortedLimited(studioTemplateRepository.selectList(normalizedScope, normalizedKeyword), limit,
                Comparator.comparing(StudioTemplate::getCreateTime, TIME_DESC)
                        .thenComparing(StudioTemplate::getId, ID_DESC));
    }

    /** 项目下变量集合列表（按创建时间升序）。 */
    public List<StudioTokenCollection> listTokenCollections(String tenantId, Long userId, boolean admin,
                                                            Long projectId, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listTokenCollections");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        return limit(studioTokenCollectionRepository.selectListByProject(projectId), limit);
    }

    /** 项目全局变量或指定页面变量列表。 */
    public List<StudioVariable> listVariables(String tenantId, Long userId, boolean admin, Long projectId,
                                              Long pageId, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listVariables");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        if (pageId != null) {
            requirePageInProject(pageId, projectId);
            return sortedLimited(studioVariableRepository.selectByPageId(pageId), limit,
                    Comparator.comparing(StudioVariable::getSortNo, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(StudioVariable::getId, Comparator.nullsLast(Comparator.naturalOrder())));
        }
        return sortedLimited(studioVariableRepository.selectGlobalByProject(projectId), limit,
                Comparator.comparing(StudioVariable::getSortNo, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(StudioVariable::getId, Comparator.nullsLast(Comparator.naturalOrder())));
    }

    /** 项目下事件列表；pageId 存在时只返回该页事件。 */
    public List<StudioEvent> listEvents(String tenantId, Long userId, boolean admin, Long projectId,
                                        Long pageId, int limit) {
        requireIdentity(tenantId, userId, "StudioQueryApplicationService.listEvents");
        requireProjectId(projectId);
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        List<StudioEvent> rows;
        if (pageId != null) {
            requirePageInProject(pageId, projectId);
            rows = studioEventRepository.selectByPageId(pageId);
        } else {
            rows = studioEventRepository.selectByProjectId(projectId);
        }
        return sortedLimited(rows, limit,
                Comparator.comparing(StudioEvent::getPageId, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(StudioEvent::getSortNo, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(StudioEvent::getId, Comparator.nullsLast(Comparator.naturalOrder())));
    }

    private void requirePageInProject(Long pageId, Long projectId) {
        StudioPage page = studioPageRepository.selectById(pageId);
        if (page == null || !projectId.equals(page.getProjectId())) {
            throw new ServiceException("页面不存在或无权访问：" + pageId);
        }
    }

    private static void requireIdentity(String tenantId, Long userId, String action) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, action);
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    private static void requireProjectId(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
    }

    private static int clampLimit(int limit) {
        return Math.max(1, Math.min(MAX_LIST_LIMIT, limit));
    }

    private static <T> List<T> limit(List<T> rows, int limit) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        int max = clampLimit(limit);
        return rows.size() <= max ? rows : rows.subList(0, max);
    }

    private static <T> List<T> sortedLimited(List<T> rows, int limit, Comparator<T> order) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<T> sorted = rows.stream().sorted(order).toList();
        int max = clampLimit(limit);
        return sorted.size() <= max ? sorted : sorted.subList(0, max);
    }
}