package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.security.StudioLoginEntryWhitelist;
import org.flowengine.studio.domain.model.entity.StudioMember;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Studio 归属访问守卫（G4-4）
 * <p>
 * 统一收口「当前用户与目标项目是否同属」的判定，供各应用服务在
 * selectById / update / deleteByIds / insert 等入口复用，避免归属校验逻辑散落各处。
 * <p>
 * 规则（：
 * <ul>
 *   <li>管理员放行（isAdmin），保留运营管理能力；</li>
 *   <li>匿名 + 该项目是「全自定义」登录入口指向的项目，放行（20261014 新增，见下）；</li>
 *   <li>项目 createBy 为空视为历史数据，放行 —— 存量数据补不齐归属，
 *       若一律拒绝会导致升级后老文档全部不可访问；</li>
 *   <li>其余情况必须 createBy == 当前登录用户，否则拒绝。</li>
 * </ul>
 * <p>
 * <b>20261214 性能改造（清单 P0-6）</b>：归属判定只需要「创建人」一个字段，原先却用
 * {@code selectById} 把整个项目行（含 library_json 组件库快照）读回来。首屏每个接口校验一次、
 * 后台水合每页再校验一次，整行读的开销与收益完全不成比例。现在：
 * <ul>
 *   <li>{@link #assertAccessible(Long)} —— 常规入口用它，只查 {@code id / create_by}；</li>
 *   <li>{@link #assertProjectAccessible(Long)} —— 仅保留给「需要拿到完整项目行」的两个调用方
 *       （项目详情、预览指纹，要用 revision / libraryJson），语义与改造前一致；</li>
 *   <li>{@link #assertProjectsAccessible(Collection)} —— 批量场景先一次性取回 id→create_by，
 *       再对去重后的项目集合校验，不再在循环里逐个查库。</li>
 * </ul>
 * 放行规则一条未改：管理员、匿名登录入口白名单、createBy 为空的历史数据仍然放行。
 */
@Component
@RequiredArgsConstructor
public class StudioAccessGuard {

    private final StudioProjectRepository studioProjectRepository;
    private final StudioLoginEntryWhitelist loginEntryWhitelist;
    /** 项目成员口径：AI 只读/写入的显式身份校验与项目列表范围保持一致 */
    private final StudioCollabRepository studioCollabRepository;

    /**
     * 校验当前用户对指定项目可访问（轻量版，不返回项目实体）。
     * <p>
     * 绝大多数调用方只关心「能不能访问」，不需要项目行本身，用这条即可。
     *
     * @throws ServiceException 项目不存在、或当前用户无权访问
     */
    public void assertAccessible(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        Map<Long, String> owners = studioProjectRepository.selectOwnersByIds(List.of(projectId));
        if (!owners.containsKey(projectId)) {
            throw new ServiceException("项目不存在或已被删除");
        }
        assertOwnership(projectId, owners.get(projectId));
    }

    /**
     * 校验当前用户对一批项目均可访问：一次查询取回全部 create_by，再逐项目套用放行规则。
     *
     * @param projectIds 项目 ID 集合（自动去重；空集合直接返回）
     * @throws ServiceException 任一项目不存在、或当前用户无权访问
     */
    public void assertProjectsAccessible(Collection<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return;
        }
        Set<Long> distinct = new LinkedHashSet<>();
        for (Long id : projectIds) {
            if (id == null) {
                throw new ServiceException("项目ID不能为空");
            }
            distinct.add(id);
        }
        if (distinct.isEmpty()) {
            return;
        }
        Map<Long, String> owners = studioProjectRepository.selectOwnersByIds(distinct);
        for (Long id : distinct) {
            if (!owners.containsKey(id)) {
                throw new ServiceException("项目不存在或已被删除");
            }
            assertOwnership(id, owners.get(id));
        }
    }

    /**
     * 校验并返回完整项目实体。
     * <p>
     * 只有确实要用项目字段（revision / libraryJson 等）的入口才走这里，
     * 其余一律用 {@link #assertAccessible(Long)} 以免读回大字段。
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
        assertOwnership(projectId, project.getCreateBy());
        return project;
    }

    /**
     * 对一批实体解析其 projectId 并校验归属（批量删除 / 批量恢复类入口用）。
     * <p>
     * 归属校验本身已经合并成一次查询（见 {@link #assertProjectsAccessible(Collection)}），
     * 但「实体 → 项目」的解析仍按 {@code projectIdResolver} 逐条进行 —— 各实体类型的仓储
     * 批量读能力不同，这里只保证项目校验不再是 N 次。
     *
     * @param ids               实体 ID 列表
     * @param projectIdResolver 由实体 ID 解析所属项目 ID；返回 null 的实体视为不存在，直接跳过
     * @param entityName        实体名（用于错误文案，如"页面""画布"）
     */
    public void assertEntitiesAccessible(List<Long> ids,
                                         Function<Long, Long> projectIdResolver,
                                         String entityName) {
        assertEntitiesAccessibleBatch(ids, batch(projectIdResolver), entityName);
    }

    /**
     * 批量实体归属校验（可批量解析版）。
     * <p>
     * 与上一条的区别只在解析方式：{@code projectIdBatchResolver} 一次拿到整批实体 ID，
     * 由调用方用仓储的列裁剪批量查询换回 id→projectId，往返次数从 N 降到 1。
     * <p>
     * 单独起名而不重载：两个 {@code Function} 参数的方法引用/ lambda 在 javac 下会互相
     * 争抢重载解析（对引用不明确），调用点可读性也差。
     *
     * @param ids                      实体 ID 列表
     * @param projectIdBatchResolver   实体 ID 集合 → （实体 ID → 项目 ID）；缺失的实体不出现在结果里
     * @param entityName               实体名（错误文案用）
     */
    public void assertEntitiesAccessibleBatch(List<Long> ids,
                                              Function<Collection<Long>, Map<Long, Long>> projectIdBatchResolver,
                                              String entityName) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Set<Long> distinctIds = new LinkedHashSet<>(ids);
        Map<Long, Long> resolved = projectIdBatchResolver == null
                ? Map.of()
                : projectIdBatchResolver.apply(distinctIds);
        List<Long> projectIds = new ArrayList<>(resolved.size());
        for (Long entityId : distinctIds) {
            Long projectId = resolved == null ? null : resolved.get(entityId);
            if (projectId != null) {
                projectIds.add(projectId);
            }
        }
        assertProjectsAccessible(projectIds);
    }

    /** 把「单条解析」适配成「批量解析」：逐条调原解析器，仍然只做一次项目校验。 */
    private static Function<Collection<Long>, Map<Long, Long>> batch(Function<Long, Long> single) {
        return ids -> {
            Map<Long, Long> out = new java.util.HashMap<>(ids.size());
            for (Long id : ids) {
                Long projectId = single.apply(id);
                if (projectId != null) {
                    out.put(id, projectId);
                }
            }
            return out;
        };
    }

    /**
     * 放行规则的唯一实现处。
     * <p>
     * 匿名预览让位：管理员把登录风格设为「全自定义」并指向 Studio 预览页时，未登录用户会被前端
     * 路由守卫直接送到该预览页，页面必需拉 preview-bundle 等项目数据；此刻没有登录用户可比对
     * createBy，走归属判定必然抛「无权访问该项目」（20261014 实测：preview-bundle 返回
     * HTTP 200 + 业务码 500，前端弹 toast 并停在重试页）。
     * 收敛条件：① 当前确实未登录；② 该项目正是配置里的登录入口项目。
     * 安全性：能走到这里的匿名请求必然是白名单已放行的那几个只读接口，写接口匿名在 Sa-Token
     * 拦截器就被 401 挡下；而 isLoginEntryProject 只认「配置里指向的那个项目」。
     *
     * @param projectId 项目 ID（错误文案与白名单判定用）
     * @param owner     项目创建人；null / 空白视为历史数据放行
     */
    /**
     * 显式身份归属校验：供 AI Action 审批通过后「以申请人身份执行」使用。
     * <p>
     * 与 {@link #assertAccessible(Long)} 规则一致（管理员、历史无归属数据放行，其余仅允许创建人），
     * 但不读取登录态，避免审批人会话覆盖申请人身份。
     */
    public void assertAccessibleOwned(Long projectId, Long userId, boolean admin) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        Map<Long, String> owners = studioProjectRepository.selectOwnersByIds(List.of(projectId));
        if (!owners.containsKey(projectId)) {
            throw new ServiceException("项目不存在或已被删除");
        }
        if (admin) {
            return;
        }
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        String owner = owners.get(projectId);
        if (owner == null || owner.isBlank()) {
            return;
        }
        if (!owner.equals(String.valueOf(userId)) && !isActiveMember(projectId, userId)) {
            throw new ServiceException("无权访问该项目");
        }
    }

    private boolean isActiveMember(Long projectId, Long userId) {
        if (studioCollabRepository == null || projectId == null || userId == null) {
            return false;
        }
        StudioMember member = studioCollabRepository.findMember(String.valueOf(projectId), String.valueOf(userId));
        return member != null && (member.getDelFlag() == null || member.getDelFlag() == 0);
    }

    private void assertOwnership(Long projectId, String owner) {
        if (LoginHelper.isAdmin()) {
            return;
        }
        if (!LoginHelper.isLogin() && loginEntryWhitelist.isLoginEntryProject(projectId)) {
            return;
        }
        if (owner == null || owner.isBlank()) {
            // 历史数据无归属标识，放行（见类注释）
            return;
        }
        if (!owner.equals(LoginHelper.getUserIdStr())) {
            throw new ServiceException("无权访问该项目");
        }
    }
}
