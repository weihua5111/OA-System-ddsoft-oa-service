package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.opinion.QuickOpinion;

import java.util.List;

/**
 * 快捷意见仓储接口（DDD 端口）
 * <p>
 * 封装 fe_workflow_quick_opinion 表的读写，应用层通过此接口管理用户预存的常用意见短语，
 * 不直接依赖 Mapper/PO。
 * <p>
 * 与 {@link QuickOpinionGroupRepository} 拆成两个端口的原因同 ProcessDefinitionQueryRepository：
 * 前者落 fe_workflow_quick_opinion_group（意见分组），本端口落 fe_workflow_quick_opinion（分组下的意见），
 * 两张表混在一个接口里会让调用方误以为同源。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface QuickOpinionRepository {

    /**
     * 按用户ID查询快捷意见列表。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code WorkflowQuickOpinionMapper.selectByUserId} 自定义 SQL，
     * {@code del_flag} 可见性与 {@code ORDER BY sort_order ASC, create_time DESC} 逐字保留。
     *
     * @param userId 用户ID
     * @return 快捷意见列表；未命中返回空列表
     */
    List<QuickOpinion> selectByUserId(Long userId);

    /**
     * 按主键查询快捷意见。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code WorkflowQuickOpinionMapper.selectById} 自定义 SQL，
     * 带 {@code del_flag} 可见性过滤。
     *
     * @param id 主键
     * @return 快捷意见；无记录返回 null
     */
    QuickOpinion selectById(Long id);

    /**
     * 新增快捷意见并返回带回填主键的实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 WorkflowQuickOpinionService 里的
     * {@code opinionMapper.insert(opinion); return opinion.getId();}——
     * MyBatis-Plus ASSIGN_ID 把生成的主键回填到 PO 上。
     *
     * @param opinion 快捷意见领域模型（id 允许为 null，由存储端生成）
     * @return 保存后的快捷意见（含回填的主键 id）
     */
    QuickOpinion insert(QuickOpinion opinion);

    /**
     * 按主键更新快捷意见（MyBatis-Plus updateById 语义：仅更新非 null 字段）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原服务里的 {@code opinionMapper.updateById(opinion)}。
     *
     * @param opinion 快捷意见领域模型（id 必须非空）
     * @return 受影响行数
     */
    int updateById(QuickOpinion opinion);

    /**
     * 按主键删除快捷意见（MyBatis-Plus deleteById 语义，物理删除）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发原服务里的 {@code opinionMapper.deleteById(opinionId)}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该走法是物理删除，与表上既有的
     * {@code del_flag} 软删除列并存。原调用点本就如此，此处保持等价。
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(Long id);
}
