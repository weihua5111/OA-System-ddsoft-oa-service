package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.flowengine.studio.domain.repository.StudioVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 版本快照应用服务（DDD Application 层）
 * <p>
 * 只增不改：保存版本时把页面当前内容整体留档，恢复时把留档原样写回页面。
 * <p>
 * 后端把 snapshot 当作不透明字符串处理，不解析其内部结构。
 * 原因是快照结构与前端节点模型的演进速度绑定，后端一旦开始解析，
 * 前端每加一种节点类型都要跟着改后端。代价是「前端必须传入与页面 content 同构的 JSON」，
 * 该约束已写入接口文档。
 *
 */
@RequiredArgsConstructor
@Service
public class StudioVersionApplicationService {

    private final StudioVersionRepository studioVersionRepository;
    /** 恢复版本要写回页面内容，这里复用页面服务以继承其大小校验与乐观锁，而不是绕过它直接写库 */
    private final StudioPageApplicationService studioPageApplicationService;
    /** 版本归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;

    /**
     * 快照字符数上限。
     * 必须与 StudioPageApplicationService 的页面内容上限保持一致 ——
     * 若允许存下超限快照，恢复时会被页面服务拒绝，等于留了一个永远打不开的版本。
     */
    private static final int MAX_SNAPSHOT_CHARS = 1_400_000;

    /** 版本标签长度上限，与建表语句的 VARCHAR(255) 对齐 */
    private static final int MAX_LABEL_LENGTH = 255;

    /** 每项目保留的版本数量上限 */
    private static final int VERSION_KEEP_COUNT = 30;

    /** 查询某项目的版本列表（不含 snapshot 大字段；G4-4 校验项目归属） */
    public List<StudioVersion> selectListByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        return studioVersionRepository.selectListByProject(projectId);
    }

    /**
     * 保存版本
     *
     * @return 新版本 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioVersion entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        // 新增版本快照必须归属当前用户项目
        studioAccessGuard.assertAccessible(entity.getProjectId());
        return insertInternal(entity, LoginHelper.getUserIdStr());
    }

    /**
     * 显式身份创建页面快照：供 AI Action 在审批通过后以申请人身份保存当前页面内容。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createSnapshotOwned(String tenantId, Long userId, boolean admin,
                                    Long projectId, Long pageId, String versionLabel) {
        return createSnapshotOwned(tenantId, userId, admin, projectId, pageId, versionLabel, null, null);
    }

    /**
     * 20261227-chenweihua：版本快照完整入口，对齐 legacy StudioVersionService.insert。
     * <p>
     * snapshot 非空时按客户端上传模式留档（原样不解析，走 insertInternal 同构校验：
     * 非空、大小上限、标签长度、nodeCount 缺省 0、项目保留上限），此时 pageId 可空且不从 DB 取快照；
     * snapshot 为空时保持既有 Action 语义，从指定页面当前内容取快照（pageId 必填且须归属项目）。
     * nodeCount 由 legacy 字段直接落库。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createSnapshotOwned(String tenantId, Long userId, boolean admin,
                                    Long projectId, Long pageId, String versionLabel,
                                    String snapshot, Integer nodeCount) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioVersionApplicationService.createSnapshotOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (projectId == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        if (snapshot != null) {
            StudioVersion entity = new StudioVersion()
                    .setProjectId(projectId)
                    .setPageId(pageId)
                    .setVersionLabel(versionLabel)
                    .setSnapshot(snapshot)
                    .setNodeCount(nodeCount);
            return insertInternal(entity, String.valueOf(userId));
        }
        if (pageId == null) {
            throw new ServiceException("项目ID与页面ID不能为空");
        }
        StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
        if (!projectId.equals(page.getProjectId())) {
            throw new ServiceException("页面不属于指定项目");
        }
        if (StringUtils.isBlank(page.getContent())) {
            throw new ServiceException("当前页面内容为空，无法保存版本");
        }
        StudioVersion entity = new StudioVersion()
                .setProjectId(projectId)
                .setPageId(pageId)
                .setVersionLabel(StringUtils.isBlank(versionLabel) ? "版本快照" : versionLabel.trim())
                .setSnapshot(page.getContent())
                .setNodeCount(nodeCount);
        return insertInternal(entity, String.valueOf(userId));
    }

    private Long insertInternal(StudioVersion entity, String operator) {
        if (StringUtils.isBlank(entity.getSnapshot())) {
            throw new ServiceException("版本快照内容不能为空");
        }
        if (entity.getSnapshot().length() > MAX_SNAPSHOT_CHARS) {
            throw new ServiceException("版本快照过大，请先拆分为多个页面再保存版本");
        }
        if (entity.getVersionLabel() != null && entity.getVersionLabel().length() > MAX_LABEL_LENGTH) {
            throw new ServiceException("版本标签不能超过 " + MAX_LABEL_LENGTH + " 个字符");
        }
        if (entity.getNodeCount() == null) {
            entity.setNodeCount(0);
        }
        entity.setCreateBy(operator);
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        studioVersionRepository.insert(entity);

        trimOverflow(entity.getProjectId());
        return entity.getId();
    }

    /**
     * 恢复到指定版本
     * <p>
     * 用页面当前的 revision 作为乐观锁条件写回，
     * 这样「恢复」与「编辑器保存」走同一套并发保护 —— 恢复过程中若另一会话已保存过，
     * 会得到明确冲突提示而不是静默覆盖掉对方的内容。
     */
    @Transactional(rollbackFor = Exception.class)
    public void restore(Long versionId) {
        StudioVersion version = studioVersionRepository.selectById(versionId);
        if (version == null) {
            throw new ServiceException("版本不存在或已被删除");
        }
        // 恢复版本前校验版本所属项目归属
        studioAccessGuard.assertAccessible(version.getProjectId());
        if (version.getPageId() == null) {
            throw new ServiceException("该版本为整文档快照，暂不支持恢复");
        }
        StudioPage current = studioPageApplicationService.selectById(version.getPageId());
        StudioPage patch = new StudioPage()
                .setId(current.getId())
                .setRevision(current.getRevision())
                .setContent(version.getSnapshot());
        studioPageApplicationService.update(patch);
    }

    /**
     * 显式身份恢复版本：供 AI Action 在审批通过后以申请人身份写回页面内容。
     *
     * @return 页面保存后的新 revision
     */
    @Transactional(rollbackFor = Exception.class)
    public int restoreOwned(String tenantId, Long userId, boolean admin, Long versionId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioVersionApplicationService.restoreOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (versionId == null) {
            throw new ServiceException("版本ID不能为空");
        }
        StudioVersion version = studioVersionRepository.selectById(versionId);
        if (version == null) {
            throw new ServiceException("版本不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(version.getProjectId(), userId, admin);
        if (version.getPageId() == null) {
            throw new ServiceException("该版本为整文档快照，暂不支持恢复");
        }
        StudioPage current = studioPageApplicationService.selectOwned(tenantId, userId, admin, version.getPageId());
        if (!version.getProjectId().equals(current.getProjectId())) {
            throw new ServiceException("版本与页面归属不一致");
        }
        return studioPageApplicationService.updateOwned(tenantId, userId, admin, current.getId(),
                current.getRevision(), null, null, null, null, version.getSnapshot());
    }

    /**
     * 删项目时级联逻辑删除该项目全部版本（G4-3）。
     * 归属校验由项目删除入口统一完成，本方法不重复校验。
     *
     * @return 删除行数
     */
    public int deleteByProjectId(Long projectId) {
        return studioVersionRepository.deleteByProjectId(projectId);
    }

    /**
     * 版本数量上限控制：只保留最近 VERSION_KEEP_COUNT 个
     * <p>
     * 清理紧跟保存执行，不交给定时任务 ——
     * 存版本是低频的用户手动操作，顺带清理的代价可以忽略；
     * 而定时任务会引入额外的调度配置与运维成本，收益不匹配。
     * 列表查询已按创建时间倒序，因此从第 VERSION_KEEP_COUNT 个之后即为溢出项。
     */
    private void trimOverflow(Long projectId) {
        List<StudioVersion> versions = studioVersionRepository.selectListByProject(projectId);
        if (versions.size() <= VERSION_KEEP_COUNT) {
            return;
        }
        for (StudioVersion stale : versions.subList(VERSION_KEEP_COUNT, versions.size())) {
            studioVersionRepository.deleteById(stale.getId());
        }
    }
}
