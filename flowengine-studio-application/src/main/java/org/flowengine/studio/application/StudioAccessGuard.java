package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Studio 归属访问守卫（G4-4）
 * <p>
 * 统一收口「当前用户与目标项目是否同属」的判定，供各应用服务在
 * selectById / update / deleteByIds / insert 等入口复用，避免归属校验逻辑散落各处。
 * <p>
 * 规则（20261001-audit）：
 * <ul>
 *   <li>管理员放行（isAdmin），保留运营管理能力；</li>
 *   <li>项目 createBy 为空视为历史数据，放行 —— 存量数据补不齐归属，
 *       若一律拒绝会导致升级后老文档全部不可访问；</li>
 *   <li>其余情况必须 createBy == 当前登录用户，否则拒绝。</li>
 * </ul>
 *
 * @author chenweihua
 */
@Component
@RequiredArgsConstructor
public class StudioAccessGuard {

    private final StudioProjectRepository studioProjectRepository;

    /**
     * 校验当前用户对指定项目可访问，返回该项目实体。
     *
     * @throws ServiceException 项目不存在、或当前用户无权访问
     */
    public StudioProject assertProjectAccessible(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        StudioProject project = studioProjectRepository.selectById(projectId);
        if (project == null) {
            throw new ServiceException("项目不存在或已被删除");
        }
        if (LoginHelper.isAdmin()) {
            return project;
        }
        String owner = project.getCreateBy();
        if (owner == null || owner.isBlank()) {
            // 历史数据无归属标识，放行（见类注释）
            return project;
        }
        if (!owner.equals(LoginHelper.getUserIdStr())) {
            throw new ServiceException("无权访问该项目");
        }
        return project;
    }

    /**
     * 对一批实体逐个解析其 projectId 并校验归属（批量删除 / 批量恢复类入口用）。
     *
     * @param ids               实体 ID 列表
     * @param projectIdResolver 由实体 ID 解析所属项目 ID；返回 null 的实体视为不存在，直接跳过
     * @param entityName        实体名（用于错误文案，如"页面""画布"）
     */
    public void assertEntitiesAccessible(java.util.List<Long> ids,
                                         java.util.function.Function<Long, Long> projectIdResolver,
                                         String entityName) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (Long id : ids) {
            Long projectId = projectIdResolver.apply(id);
            if (projectId == null) {
                continue;
            }
            assertProjectAccessible(projectId);
        }
    }
}