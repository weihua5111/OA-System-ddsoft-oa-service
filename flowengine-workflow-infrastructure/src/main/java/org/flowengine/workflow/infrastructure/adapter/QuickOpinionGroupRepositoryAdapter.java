package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.opinion.QuickOpinionGroup;
import org.flowengine.workflow.domain.repository.QuickOpinionGroupRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowQuickOpinionGroupMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowQuickOpinionGroupPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 快捷意见分组仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link WorkflowQuickOpinionGroupMapper} 操作 fe_workflow_quick_opinion_group 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils），自定义 SQL 原样转发。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class QuickOpinionGroupRepositoryAdapter implements QuickOpinionGroupRepository {

    private final WorkflowQuickOpinionGroupMapper groupMapper;

    @Override
    public List<QuickOpinionGroup> selectByUserId(Long userId) {
        return toDomainList(groupMapper.selectByUserId(userId));
    }

    @Override
    public QuickOpinionGroup selectById(Long id) {
        return toDomain(groupMapper.selectById(id));
    }

    /**
     * 新增意见分组并返回带回填主键的实例：MP ASSIGN_ID 会把主键回填到 PO 上。
     */
    @Override
    public QuickOpinionGroup insert(QuickOpinionGroup group) {
        WorkflowQuickOpinionGroupPO po = toPO(group);
        groupMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public int updateById(QuickOpinionGroup group) {
        return groupMapper.updateById(toPO(group));
    }

    @Override
    public int deleteById(Long id) {
        return groupMapper.deleteById(id);
    }

    private List<QuickOpinionGroup> toDomainList(List<WorkflowQuickOpinionGroupPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(QuickOpinionGroupRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static QuickOpinionGroup toDomain(WorkflowQuickOpinionGroupPO po) {
        if (po == null) {
            return null;
        }
        QuickOpinionGroup group = new QuickOpinionGroup();
        group.setId(po.getId());
        group.setUserId(po.getUserId());
        group.setGroupName(po.getGroupName());
        group.setSortOrder(po.getSortOrder());
        group.setCreateTime(po.getCreateTime());
        return group;
    }

    private static WorkflowQuickOpinionGroupPO toPO(QuickOpinionGroup group) {
        if (group == null) {
            return null;
        }
        WorkflowQuickOpinionGroupPO po = new WorkflowQuickOpinionGroupPO();
        po.setId(group.getId());
        po.setUserId(group.getUserId());
        po.setGroupName(group.getGroupName());
        po.setSortOrder(group.getSortOrder());
        po.setCreateTime(group.getCreateTime());
        return po;
    }
}
