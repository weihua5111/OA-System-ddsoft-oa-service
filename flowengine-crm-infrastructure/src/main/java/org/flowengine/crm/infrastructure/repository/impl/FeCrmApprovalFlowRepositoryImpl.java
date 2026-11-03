package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.entity.FeCrmApprovalFlow;
import org.flowengine.crm.domain.query.ApprovalFlowQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalFlowRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalFlowMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalFlowPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmApprovalFlowConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261104-chenweihua
 * 审批动作流水仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>步序 nextStepNo</b>：取该单已有的最大 step_no 再加一。
 * 用「查一行排序取最大」而不是 count —— count 给出的是条数，
 * 审批单被删除重建后步序会从 1 重新开始，而轨迹要能看出这是第几次提交。
 */
@Repository
@RequiredArgsConstructor
public class FeCrmApprovalFlowRepositoryImpl implements FeCrmApprovalFlowRepository {

    private final FeCrmApprovalFlowMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";

    /** 列表上限：轨迹不会很长，但仍然不设上限地拉是坏习惯 */
    private static final int LIST_LIMIT = 500;

    /**
     * 算「审批级」的动作：转他人审批 / 通过 / 否决 / 驳回各占一级。
     * 提交与撤销不算级 —— 提交是进入流程，撤销是退出流程。
     */
    private static final List<String> APPROVAL_LEVEL_ACTIONS = List.of("approve", "reject", "return", "transfer");

    @Override
    public Long insert(FeCrmApprovalFlow entity) {
        FeCrmApprovalFlowPO po = FeCrmApprovalFlowConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public List<FeCrmApprovalFlow> selectList(ApprovalFlowQuery query) {
        LambdaQueryWrapper<FeCrmApprovalFlowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmApprovalFlowPO::getDelFlag, NOT_DELETED);
        if (query != null) {
            wrapper.eq(query.getApprovalId() != null, FeCrmApprovalFlowPO::getApprovalId, query.getApprovalId())
                    .eq(query.getBizId() != null, FeCrmApprovalFlowPO::getBizId, query.getBizId())
                    .eq(StringUtils.isNotBlank(query.getBizType()), FeCrmApprovalFlowPO::getBizType, query.getBizType())
                    .eq(StringUtils.isNotBlank(query.getAction()), FeCrmApprovalFlowPO::getAction, query.getAction())
                    .ge(query.getTimeStart() != null, FeCrmApprovalFlowPO::getOperateTime, query.getTimeStart())
                    .le(query.getTimeEnd() != null, FeCrmApprovalFlowPO::getOperateTime, query.getTimeEnd());
        }
        wrapper.orderByAsc(FeCrmApprovalFlowPO::getStepNo)
                .orderByAsc(FeCrmApprovalFlowPO::getOperateTime)
                .orderByAsc(FeCrmApprovalFlowPO::getId)
                .last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmApprovalFlowConverter::toDomain).toList();
    }

    @Override
    public Integer nextStepNo(String bizType, Long bizId) {
        if (bizType == null || bizId == null) {
            return 1;
        }
        LambdaQueryWrapper<FeCrmApprovalFlowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmApprovalFlowPO::getDelFlag, NOT_DELETED)
                .eq(FeCrmApprovalFlowPO::getBizType, bizType)
                .eq(FeCrmApprovalFlowPO::getBizId, bizId)
                .orderByDesc(FeCrmApprovalFlowPO::getStepNo)
                .last("LIMIT 1");
        FeCrmApprovalFlowPO last = mapper.selectOne(wrapper);
        if (last == null || last.getStepNo() == null) {
            return 1;
        }
        return last.getStepNo() + 1;
    }

    @Override
    public Integer nextApprovalLevel(Long approvalId) {
        if (approvalId == null) {
            return 1;
        }
        LambdaQueryWrapper<FeCrmApprovalFlowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmApprovalFlowPO::getDelFlag, NOT_DELETED)
                .eq(FeCrmApprovalFlowPO::getApprovalId, approvalId)
                .in(FeCrmApprovalFlowPO::getAction, APPROVAL_LEVEL_ACTIONS)
                .last("LIMIT " + LIST_LIMIT);
        long count = mapper.selectCount(wrapper);
        return (int) count + 1;
    }
}
