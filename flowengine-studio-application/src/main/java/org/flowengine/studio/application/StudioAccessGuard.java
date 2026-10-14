package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.security.StudioLoginEntryWhitelist;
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
 *   <li>匿名 + 该项目是「全自定义」登录入口指向的项目，放行（20261014 新增，见下）；</li>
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
    private final StudioLoginEntryWhitelist loginEntryWhitelist;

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
        // 20261014-chenweihua：匿名预览让位。
        //
        // 管理员把登录风格设为「全自定义」并指向 Studio 预览页时，未登录用户会被前端路由守卫
        // 直接送到该预览页，页面必需拉 preview-bundle 等项目数据；此刻没有登录用户可比对
        // createBy，走下面的归属判定必然抛「无权访问该项目」
        // （20261014 实测：preview-bundle 返回 HTTP 200 + 业务码 500「无权访问该项目」，
        // 前端弹 toast 并停在「the backend request error + 重试」页）。
        //
        // 收敛条件：① 当前确实未登录；② 该项目正是配置里的登录入口项目。
        // 安全性：能走到这里的匿名请求必然是白名单已放行的那三个只读接口
        // （preview-bundle / variable / event / variable-page），写接口匿名在
        // Sa-Token 拦截器就被 401 挡下，根本到不了业务层；
        // 而 isLoginEntryProject 只认「配置里指向的那个项目」，别的项目仍按原规则拒绝。
        if (!LoginHelper.isLogin() && loginEntryWhitelist.isLoginEntryProject(projectId)) {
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