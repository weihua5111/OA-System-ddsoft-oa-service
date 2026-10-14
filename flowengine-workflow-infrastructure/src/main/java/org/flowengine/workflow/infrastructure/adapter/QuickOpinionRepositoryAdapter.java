package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.opinion.QuickOpinion;
import org.flowengine.workflow.domain.repository.QuickOpinionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowQuickOpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowQuickOpinionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 快捷意见仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link WorkflowQuickOpinionMapper} 操作 fe_workflow_quick_opinion 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils），自定义 SQL 原样转发。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class QuickOpinionRepositoryAdapter implements QuickOpinionRepository {

    private final WorkflowQuickOpinionMapper opinionMapper;

    @Override
    public List<QuickOpinion> selectByUserId(Long userId) {
        return toDomainList(opinionMapper.selectByUserId(userId));
    }

    @Override
    public QuickOpinion selectById(Long id) {
        return toDomain(opinionMapper.selectById(id));
    }

    /**
     * 新增快捷意见并返回带回填主键的实例：MP ASSIGN_ID 会把主键回填到 PO 上。
     */
    @Override
    public QuickOpinion insert(QuickOpinion opinion) {
        WorkflowQuickOpinionPO po = toPO(opinion);
        opinionMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public int updateById(QuickOpinion opinion) {
        return opinionMapper.updateById(toPO(opinion));
    }

    @Override
    public int deleteById(Long id) {
        return opinionMapper.deleteById(id);
    }

    private List<QuickOpinion> toDomainList(List<WorkflowQuickOpinionPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(QuickOpinionRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static QuickOpinion toDomain(WorkflowQuickOpinionPO po) {
        if (po == null) {
            return null;
        }
        QuickOpinion opinion = new QuickOpinion();
        opinion.setId(po.getId());
        opinion.setUserId(po.getUserId());
        opinion.setGroupId(po.getGroupId());
        opinion.setOpinionText(po.getOpinionText());
        opinion.setSortOrder(po.getSortOrder());
        opinion.setCreateTime(po.getCreateTime());
        opinion.setUpdateTime(po.getUpdateTime());
        return opinion;
    }

    private static WorkflowQuickOpinionPO toPO(QuickOpinion opinion) {
        if (opinion == null) {
            return null;
        }
        WorkflowQuickOpinionPO po = new WorkflowQuickOpinionPO();
        po.setId(opinion.getId());
        po.setUserId(opinion.getUserId());
        po.setGroupId(opinion.getGroupId());
        po.setOpinionText(opinion.getOpinionText());
        po.setSortOrder(opinion.getSortOrder());
        po.setCreateTime(opinion.getCreateTime());
        po.setUpdateTime(opinion.getUpdateTime());
        return po;
    }
}
