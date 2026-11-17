package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerApprovalTask;
import org.flowengine.partner.domain.query.FePartnerApprovalTaskQuery;
import org.flowengine.partner.domain.repository.FePartnerApprovalTaskRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerApprovalTaskPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerApprovalTaskConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerApprovalTaskMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 统一审批待办仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：SLA 排序为跨 source 派生计算（零裸 SQL）⇒ selectList 无分页（过滤 source/status/keyword，order id asc），
 * 由应用层内存 SLA 排序+分页。仅 task/list + handle ⇒ 无 insert/delete；handle 经 update（无 version，不做乐观锁）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerApprovalTaskRepositoryImpl implements FePartnerApprovalTaskRepository {

    private final FePartnerApprovalTaskMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<FePartnerApprovalTask> selectList(FePartnerApprovalTaskQuery query) {
        boolean hasKeyword = query.getKeyword() != null && !query.getKeyword().isBlank();
        String keyword = hasKeyword ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<FePartnerApprovalTaskPO> wrapper = new LambdaQueryWrapper<FePartnerApprovalTaskPO>()
                .eq(FePartnerApprovalTaskPO::getDelFlag, NOT_DELETED)
                .eq(query.getSource() != null && !query.getSource().isBlank(), FePartnerApprovalTaskPO::getSource, query.getSource())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerApprovalTaskPO::getStatus, query.getStatus())
                .and(hasKeyword, w -> w.like(FePartnerApprovalTaskPO::getTitle, keyword)
                        .or().like(FePartnerApprovalTaskPO::getBizNo, keyword)
                        .or().like(FePartnerApprovalTaskPO::getSubmitter, keyword))
                .orderByAsc(FePartnerApprovalTaskPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerApprovalTaskConverter::toDomain).toList();
    }

    @Override
    public FePartnerApprovalTask selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerApprovalTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerApprovalTaskPO::getId, id)
                .eq(FePartnerApprovalTaskPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerApprovalTaskConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int update(FePartnerApprovalTask entity) {
        return mapper.updateById(FePartnerApprovalTaskConverter.toPO(entity));
    }
}
