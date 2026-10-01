package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioComponentSet;
import org.flowengine.studio.domain.repository.StudioComponentSetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 组件集应用服务（DDD Application 层）
 * <p>
 * 组件集是变体矩阵的容器：它只描述「有哪些变体轴、轴上有哪些取值」，
 * 成员本身仍是 studio_component 记录（通过 setId 归属），因此这里不做成员编排，
 * 新增 / 删除成员分别走组件接口。
 *
 * @author chenweihua
 */
@RequiredArgsConstructor
@Service
public class StudioComponentSetApplicationService {

    private final StudioComponentSetRepository studioComponentSetRepository;
    /** 20261001-audit（G4-4）：组件集归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;

    /** 组件集名称长度上限，与建表语句的 VARCHAR(200) 对齐 */
    private static final int MAX_NAME_LENGTH = 200;

    /** 查询某项目的全部组件集（G4-4 校验项目归属） */
    public List<StudioComponentSet> selectListByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertProjectAccessible(projectId);
        return studioComponentSetRepository.selectListByProject(projectId);
    }

    /**
     * 创建组件集（G4-4：必须归属当前用户项目）
     * <p>
     * 20260916-chenweihua: variantAxes 是必填项（建表语句为 NOT NULL）。
     * 没有轴的组件集在界面上无法渲染成矩阵，允许创建只会产出打不开的空集。
     *
     * @return 新组件集 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioComponentSet entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertProjectAccessible(entity.getProjectId());
        if (StringUtils.isBlank(entity.getSetName())) {
            throw new ServiceException("组件集名称不能为空");
        }
        if (entity.getSetName().length() > MAX_NAME_LENGTH) {
            throw new ServiceException("组件集名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        if (StringUtils.isBlank(entity.getVariantAxes())) {
            throw new ServiceException("变体轴定义不能为空");
        }
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        studioComponentSetRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 更新组件集
     * <p>
     * 20260916-chenweihua: 允许改轴定义。缩轴时不做成员清理 —— 成员组件上残留的
     * variantValues 会指向已不存在的取值，渲染时按「无匹配变体」处理即可；
     * 若在后端连带删成员，用户误改轴定义就会丢数据。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(StudioComponentSet entity) {
        if (entity.getId() == null) {
            throw new ServiceException("组件集ID不能为空");
        }
        // 先确认存在，避免 updateById 影响 0 行却返回成功
        StudioComponentSet exist = studioComponentSetRepository.selectById(entity.getId());
        if (exist == null) {
            throw new ServiceException("组件集不存在或已被删除");
        }
        // 20261001-audit（G4-4）：更新前校验组件集归属
        studioAccessGuard.assertProjectAccessible(exist.getProjectId());
        if (StringUtils.isNotBlank(entity.getSetName()) && entity.getSetName().length() > MAX_NAME_LENGTH) {
            throw new ServiceException("组件集名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        entity.setUpdateTime(LocalDateTime.now());
        studioComponentSetRepository.updateById(entity);
    }

    /**
     * 批量删除组件集。成员组件的 setId 不在此清 —— 前端/组件更新路径自行改归属，
     * 避免后端扫全表改成员。
     * 20260919-chenweihua
     */
@Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的组件集");
        }
        studioAccessGuard.assertEntitiesAccessible(ids, id -> {
            StudioComponentSet s = studioComponentSetRepository.selectById(id);
            return s == null ? null : s.getProjectId();
        }, "组件集");
        studioComponentSetRepository.deleteByIds(ids);
    }
        /**
     * 删项目时级联逻辑删除该项目全部组件集（G4-3）。
     * 归属校验由项目删除入口统一完成，本方法不重复校验。
     *
     * @return 删除行数
     */
    public int deleteByProjectId(Long projectId) {
        return studioComponentSetRepository.deleteByProjectId(projectId);
    }
}
