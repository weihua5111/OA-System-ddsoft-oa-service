package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.opinion.QuickOpinionGroup;

import java.util.List;

/**
 * 快捷意见分组仓储接口（DDD 端口）
 * <p>
 * 封装 fe_workflow_quick_opinion_group 表的读写，应用层通过此接口管理意见分组，
 * 不直接依赖 Mapper/PO。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface QuickOpinionGroupRepository {

    /**
     * 按用户ID查询意见分组列表。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code WorkflowQuickOpinionGroupMapper.selectByUserId} 自定义 SQL，
     * {@code del_flag} 可见性与 {@code ORDER BY sort_order ASC, create_time DESC} 逐字保留。
     *
     * @param userId 用户ID
     * @return 分组列表；未命中返回空列表
     */
    List<QuickOpinionGroup> selectByUserId(Long userId);

    /**
     * 按主键查询意见分组。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code WorkflowQuickOpinionGroupMapper.selectById} 自定义 SQL，
     * 带 {@code del_flag} 可见性过滤。
     *
     * @param id 主键
     * @return 分组；无记录返回 null
     */
    QuickOpinionGroup selectById(Long id);

    /**
     * 新增意见分组并返回带回填主键的实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 WorkflowQuickOpinionService 里的
     * {@code groupMapper.insert(group); return group.getId();}。
     *
     * @param group 分组领域模型（id 允许为 null，由存储端生成）
     * @return 保存后的分组（含回填的主键 id）
     */
    QuickOpinionGroup insert(QuickOpinionGroup group);

    /**
     * 按主键更新意见分组（MyBatis-Plus updateById 语义：仅更新非 null 字段）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原服务里的 {@code groupMapper.updateById(group)}。
     *
     * @param group 分组领域模型（id 必须非空）
     * @return 受影响行数
     */
    int updateById(QuickOpinionGroup group);

    /**
     * 按主键删除意见分组（MyBatis-Plus deleteById 语义，物理删除）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发原服务里的 {@code groupMapper.deleteById(groupId)}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：物理删除与表上既有的 {@code del_flag} 软删除列并存，
     * 且删除分组不级联清理其下意见。原调用点本就如此，此处保持等价。
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(Long id);
}
