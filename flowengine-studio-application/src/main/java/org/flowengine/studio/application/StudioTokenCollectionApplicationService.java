package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import org.flowengine.studio.domain.repository.StudioTokenCollectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 变量集合应用服务（DDD Application 层）
 * <p>
 * Design Token 的读写入口。变量支持「字面量」与「别名引用」两种取值，
 * modes / tokens 都是 JSON 字符串，后端只做长度与必填校验，不解析其内部结构 ——
 * 变量类型的演进比后端发布频繁得多，后端一旦开始校验结构，
 * 每次前端新增一种变量类型都会变成一次后端改版。
 *
 */
@RequiredArgsConstructor
@Service
public class StudioTokenCollectionApplicationService {

    private final StudioTokenCollectionRepository studioTokenCollectionRepository;
    /** 变量集合归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;

    /** 集合名称长度上限，与建表语句的 VARCHAR(200) 对齐 */
    private static final int MAX_NAME_LENGTH = 200;

    /** 查询某项目的全部变量集合（G4-4 校验项目归属） */
    public List<StudioTokenCollection> selectListByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        return studioTokenCollectionRepository.selectListByProject(projectId);
    }

    /**
     * 创建变量集合（G4-4：必须归属当前用户项目）
     *
     * @return 新集合 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioTokenCollection entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(entity.getProjectId());
        if (StringUtils.isBlank(entity.getCollectionName())) {
            throw new ServiceException("变量集合名称不能为空");
        }
        if (entity.getCollectionName().length() > MAX_NAME_LENGTH) {
            throw new ServiceException("变量集合名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        // 新建的集合一律可写；isReadonly 只用于标记内置集合，不能由前端在创建时指定
        entity.setIsReadonly("0");
        studioTokenCollectionRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 更新变量集合（含 tokens）
     * <p>
     * 只读集合一律拒绝更新。
     * isReadonly 的语义是「内置集合」，其取值由代码维护，
     * 若允许前端改写，下次前端升级时会与内置定义冲突，且用户改过的值会被静默覆盖。
     * <p>
     * 文档 07 §4.5 规定内置集合「可改值不可删」。
     * 因此只读集合允许改 modes / tokens 字面量，仍禁止改名与改只读标记。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(StudioTokenCollection entity) {
        if (entity.getId() == null) {
            throw new ServiceException("变量集合ID不能为空");
        }
        StudioTokenCollection exist = studioTokenCollectionRepository.selectById(entity.getId());
        if (exist == null) {
            throw new ServiceException("变量集合不存在或已被删除");
        }
        // 更新前校验集合归属
        studioAccessGuard.assertAccessible(exist.getProjectId());
        boolean readonly = "1".equals(exist.getIsReadonly());
        if (readonly) {
            // 内置集：只接受 modes / tokens；改名直接拒
            if (StringUtils.isNotBlank(entity.getCollectionName())
                    && !entity.getCollectionName().equals(exist.getCollectionName())) {
                throw new ServiceException("内置变量集合不能改名");
            }
            entity.setCollectionName(null);
            entity.setProjectId(null);
        } else if (StringUtils.isNotBlank(entity.getCollectionName())
                && entity.getCollectionName().length() > MAX_NAME_LENGTH) {
            throw new ServiceException("变量集合名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        entity.setUpdateTime(LocalDateTime.now());
        // 只读标记不允许通过更新接口改写
        entity.setIsReadonly(null);
        studioTokenCollectionRepository.updateById(entity);
    }

    /**
     * 批量删除变量集合。内置只读集合拒绝删除（文档 07 §4.5）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        deleteChecked(ids, null, null);
    }

    /**
     * 显式身份创建变量集合（AI Action 审批通过后以申请人身份执行一次）。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioTokenCollection createOwned(String tenantId, Long userId, boolean admin, Long projectId,
                                            String collectionName, String modes, String tokens) {
        requireIdentity(tenantId, userId, "StudioTokenCollectionApplicationService.createOwned");
        if (projectId == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        String name = collectionName == null ? null : collectionName.trim();
        if (StringUtils.isBlank(name)) {
            throw new ServiceException("变量集合名称不能为空");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new ServiceException("变量集合名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        LocalDateTime now = LocalDateTime.now();
        String uid = String.valueOf(userId);
        StudioTokenCollection entity = new StudioTokenCollection()
                .setProjectId(projectId)
                .setCollectionName(name)
                .setModes(modes)
                .setTokens(tokens)
                .setIsReadonly("0")
                .setCreateBy(uid)
                .setCreateTime(now)
                .setUpdateBy(uid)
                .setUpdateTime(now)
                .setDelFlag("0");
        studioTokenCollectionRepository.insert(entity);
        return entity;
    }

    /**
     * 显式身份更新变量集合；内置只读集合仅允许改 modes/tokens，禁止改名。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateOwned(String tenantId, Long userId, boolean admin, Long id, String collectionName,
                            String modes, String tokens) {
        requireIdentity(tenantId, userId, "StudioTokenCollectionApplicationService.updateOwned");
        if (id == null) {
            throw new ServiceException("变量集合ID不能为空");
        }
        StudioTokenCollection exist = studioTokenCollectionRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("变量集合不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(exist.getProjectId(), userId, admin);
        String name = collectionName == null ? null : collectionName.trim();
        boolean readonly = "1".equals(exist.getIsReadonly());
        if (readonly) {
            if (StringUtils.isNotBlank(name) && !name.equals(exist.getCollectionName())) {
                throw new ServiceException("内置变量集合不能改名");
            }
            name = null;
        } else if (name != null && name.length() > MAX_NAME_LENGTH) {
            throw new ServiceException("变量集合名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        StudioTokenCollection patch = new StudioTokenCollection()
                .setId(id)
                .setCollectionName(name)
                .setModes(modes)
                .setTokens(tokens)
                .setUpdateBy(String.valueOf(userId))
                .setUpdateTime(LocalDateTime.now());
        if (studioTokenCollectionRepository.updateById(patch) == 0) {
            throw new ServiceException("变量集合不存在或已被删除");
        }
    }

    /**
     * 显式身份批量删除变量集合；先全量校验归属与只读标记，再执行逻辑删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteOwned(String tenantId, Long userId, boolean admin, List<Long> ids) {
        requireIdentity(tenantId, userId, "StudioTokenCollectionApplicationService.deleteOwned");
        return deleteChecked(ids, userId, admin);
    }

    private int deleteChecked(List<Long> ids, Long userId, Boolean admin) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的变量集合");
        }
        List<Long> distinct = ids.stream().distinct().toList();
        List<Long> targets = new java.util.ArrayList<>(distinct.size());
        for (Long id : distinct) {
            StudioTokenCollection exist = studioTokenCollectionRepository.selectById(id);
            if (exist == null) {
                continue;
            }
            if (userId != null) {
                studioAccessGuard.assertAccessibleOwned(exist.getProjectId(), userId, admin);
            } else {
                studioAccessGuard.assertAccessible(exist.getProjectId());
            }
            if ("1".equals(exist.getIsReadonly())) {
                throw new ServiceException("内置变量集合不能删除");
            }
            targets.add(id);
        }
        if (targets.isEmpty()) {
            throw new ServiceException("变量集合不存在或已被删除");
        }
        int rows = studioTokenCollectionRepository.deleteByIds(targets);
        if (rows == 0) {
            throw new ServiceException("变量集合不存在或已被删除");
        }
        return rows;
    }

    private static void requireIdentity(String tenantId, Long userId, String action) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, action);
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    /**
     * 删项目时级联逻辑删除该项目全部变量集合（G4-3）。
     * 归属校验由项目删除入口统一完成，本方法不重复校验。
     *
     * @return 删除行数
     */
    public int deleteByProjectId(Long projectId) {
        return studioTokenCollectionRepository.deleteByProjectId(projectId);
    }
}
