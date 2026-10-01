package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioComponent;
import org.flowengine.studio.domain.repository.StudioComponentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 组件应用服务（DDD Application 层）
 * <p>
 * 管理「主组件」定义。画布上的实例节点不落在本表 —— 实例只存 componentId 与覆盖差异，
 * 主体结构随页面 content 一起保存，因此这里不参与编辑器的高频保存路径。
 *
 * @author chenweihua
 */
@RequiredArgsConstructor
@Service
public class StudioComponentApplicationService {

    private final StudioComponentRepository studioComponentRepository;
    /** 20261001-audit（G4-4）：组件归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;

    /** 组件名称长度上限，与建表语句的 VARCHAR(200) 对齐 */
    private static final int MAX_NAME_LENGTH = 200;

    /** 查询某项目的全部组件定义（含变体取值，供组件面板分组展示；G4-4 校验项目归属） */
    public List<StudioComponent> selectListByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertProjectAccessible(projectId);
        return studioComponentRepository.selectListByProject(projectId);
    }

    /** 查询组件详情（G4-4 校验组件所属项目归属） */
    public StudioComponent selectById(Long id) {
        StudioComponent component = studioComponentRepository.selectById(id);
        if (component == null) {
            throw new ServiceException("组件不存在或已被删除");
        }
        studioAccessGuard.assertProjectAccessible(component.getProjectId());
        return component;
    }

    /**
     * 创建主组件
     * <p>
     * 20260916-chenweihua: mainNodeId 必填且同项目内唯一。它是画布节点到本表的关联键，
     * 一个画布节点对应两条组件定义时，「重置实例覆盖」这类操作的结果将取决于查询顺序，行为不可预期。
     * 这里用「查项目内列表判重」而不是加唯一索引 —— 本表是逻辑删除，
     * 被删除的历史行仍会占用唯一索引键，反而会让正常创建失败。
     *
     * @return 新组件 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioComponent entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        // 20261001-audit（G4-4）：新增组件必须归属当前用户项目
        studioAccessGuard.assertProjectAccessible(entity.getProjectId());
        validate(entity, true);
        checkMainNodeUnique(entity.getProjectId(), entity.getMainNodeId(), null);
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        studioComponentRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 更新组件定义
     * <p>
     * 本表没有 revision 列，不参与乐观锁：组件定义只由「创建组件 / 编辑组件」这条低频路径写入，
     * 不存在编辑器那种长时间会话的并发覆盖场景。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(StudioComponent entity) {
        if (entity.getId() == null) {
            throw new ServiceException("组件ID不能为空");
        }
        // 先取存量：前端可能只传要改的字段，projectId / mainNodeId 缺失时要用存量值补全再做校验
        StudioComponent exist = selectById(entity.getId());
        // 20261001-audit（G4-4）：selectById 已带归属校验，此处无需重复
        if (entity.getProjectId() == null) {
            entity.setProjectId(exist.getProjectId());
        }
        if (StringUtils.isBlank(entity.getMainNodeId())) {
            entity.setMainNodeId(exist.getMainNodeId());
        }
        validate(entity, false);
        if (!entity.getMainNodeId().equals(exist.getMainNodeId())) {
            // 只有关联键真的变了才查重，避免每次改名字都多一次项目内全量查询
            checkMainNodeUnique(entity.getProjectId(), entity.getMainNodeId(), entity.getId());
        }
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        entity.setUpdateTime(LocalDateTime.now());
        studioComponentRepository.updateById(entity);
    }

    /**
     * 批量删除主组件
     * <p>
     * 20260916-chenweihua: 只逻辑删除组件定义，不去改页面 content 里的实例节点。
     * content 是前端自有的 JSON 结构，后端不解析、不重写；前端在拿到删除结果后自行清理画布实例，
     * 否则后端每改一次 content 都要完整反序列化数 MB 快照，代价远高于收益。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的组件");
        }
        studioAccessGuard.assertEntitiesAccessible(ids, id -> {
            StudioComponent c = studioComponentRepository.selectById(id);
            return c == null ? null : c.getProjectId();
        }, "组件");
        studioComponentRepository.deleteByIds(ids);
    }

    /**
     * 删项目时级联逻辑删除该项目全部组件（G4-3）。
     * 归属校验由项目删除入口统一完成，本方法不重复校验。
     *
     * @return 删除行数
     */
    public int deleteByProjectId(Long projectId) {
        return studioComponentRepository.deleteByProjectId(projectId);
    }

    /** 参数校验 */
    private void validate(StudioComponent entity, boolean isInsert) {
        if (isInsert && entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        if (StringUtils.isBlank(entity.getComponentName())) {
            throw new ServiceException("组件名称不能为空");
        }
        if (entity.getComponentName().length() > MAX_NAME_LENGTH) {
            throw new ServiceException("组件名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        if (StringUtils.isBlank(entity.getMainNodeId())) {
            throw new ServiceException("主组件节点ID不能为空");
        }
    }

    /**
     * 校验同项目内 mainNodeId 不重复
     *
     * @param excludeId 需要排除的组件 ID（更新场景传入自身，否则会与自己判重）
     */
    private void checkMainNodeUnique(Long projectId, String mainNodeId, Long excludeId) {
        boolean duplicated = studioComponentRepository.selectListByProject(projectId).stream()
                .anyMatch(item -> mainNodeId.equals(item.getMainNodeId())
                        && (excludeId == null || !excludeId.equals(item.getId())));
        if (duplicated) {
            throw new ServiceException("该画布节点已登记过组件定义，请勿重复创建");
        }
    }
}
