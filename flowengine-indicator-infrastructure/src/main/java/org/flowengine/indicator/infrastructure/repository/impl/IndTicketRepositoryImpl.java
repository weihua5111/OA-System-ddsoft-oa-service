package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndSupervision;
import org.flowengine.indicator.domain.model.IndTicket;
import org.flowengine.indicator.domain.model.IndTicketFlow;
import org.flowengine.indicator.domain.repository.IndTicketRepository;
import org.flowengine.indicator.infrastructure.mapper.IndSupervisionMapper;
import org.flowengine.indicator.infrastructure.mapper.IndTicketFlowMapper;
import org.flowengine.indicator.infrastructure.mapper.IndTicketMapper;
import org.flowengine.indicator.infrastructure.persistence.IndSupervisionPO;
import org.flowengine.indicator.infrastructure.persistence.IndTicketFlowPO;
import org.flowengine.indicator.infrastructure.persistence.IndTicketPO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndGovernanceModelConverter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 工单与督办仓储实现。工单流转步骤按 sort_no 升序装配进 flow[]。
 */
@RequiredArgsConstructor
@Repository
public class IndTicketRepositoryImpl implements IndTicketRepository {

    private final IndTicketMapper ticketMapper;
    private final IndTicketFlowMapper flowMapper;
    private final IndSupervisionMapper supervisionMapper;

    private static final String NOT_DELETED = "0";

    @Override
    public IndPage<IndTicket> findTickets(IndQuery query) {
        LambdaQueryWrapper<IndTicketPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndTicketPO::getDelFlag, NOT_DELETED)
            .eq(query.getType() != null && !query.getType().isBlank(), IndTicketPO::getType, query.getType())
            .eq(query.getStatus() != null && !query.getStatus().isBlank(), IndTicketPO::getStatus, query.getStatus())
            .orderByAsc(IndTicketPO::getId);
        List<IndTicketPO> pos = ticketMapper.selectList(wrapper);
        List<IndTicket> list = assemble(pos);
        return IndPage.of(list, list.size());
    }

    @Override
    public List<IndTicket> findAllTickets() {
        List<IndTicketPO> pos = ticketMapper.selectList(Wrappers.<IndTicketPO>lambdaQuery()
                .eq(IndTicketPO::getDelFlag, NOT_DELETED));
        return assemble(pos);
    }

    @Override
    public List<IndSupervision> findSupervisions() {
        return supervisionMapper.selectList(Wrappers.<IndSupervisionPO>lambdaQuery()
                .eq(IndSupervisionPO::getDelFlag, NOT_DELETED)
                .orderByAsc(IndSupervisionPO::getId))
                .stream()
                .map(IndGovernanceModelConverter::toSupervision)
                .toList();
    }

    @Override
    public IndTicket findTicketById(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        IndTicketPO po = ticketMapper.selectOne(Wrappers.<IndTicketPO>lambdaQuery()
            .eq(IndTicketPO::getId, id)
            .eq(IndTicketPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1"));
        if (po == null) {
            return null;
        }
        List<IndTicket> list = assemble(List.of(po));
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public int countTickets() {
        Long count = ticketMapper.selectCount(Wrappers.<IndTicketPO>lambdaQuery()
            .eq(IndTicketPO::getDelFlag, NOT_DELETED));
        return count != null ? count.intValue() : 0;
    }

    @Override
    public void insertTicket(IndTicket ticket) {
        IndTicketPO po = IndGovernanceModelConverter.toTicketPO(ticket);
        po.setDelFlag(NOT_DELETED);
        po.setTenantId(IndWriteSupport.tenantId());
        po.setVersion(0);
        Long userId = IndWriteSupport.userId();
        java.time.LocalDateTime now = IndWriteSupport.now();
        po.setCreateBy(userId);
        po.setCreateTime(now);
        po.setUpdateBy(userId);
        po.setUpdateTime(now);
        ticketMapper.insert(po);
        insertFlows(ticket);
    }

    @Override
    public void updateTicket(IndTicket ticket) {
        IndTicketPO po = IndGovernanceModelConverter.toTicketPO(ticket);
        po.setUpdateBy(IndWriteSupport.userId());
        po.setUpdateTime(IndWriteSupport.now());
        ticketMapper.updateById(po);
        // 流转步骤无 del_flag：物理删旧插新（步骤数固定 4，全量覆盖语义最简）
        flowMapper.delete(Wrappers.<IndTicketFlowPO>lambdaQuery()
            .eq(IndTicketFlowPO::getTicketId, ticket.getId()));
        insertFlows(ticket);
    }

    private void insertFlows(IndTicket ticket) {
        if (ticket.getFlow() == null) {
            return;
        }
        int sortNo = 1;
        for (IndTicketFlow f : ticket.getFlow()) {
            IndTicketFlowPO fp = IndGovernanceModelConverter.toTicketFlowPO(ticket.getId(), f, sortNo++);
            fp.setTenantId(IndWriteSupport.tenantId());
            flowMapper.insert(fp);
        }
    }

    @Override
    public IndSupervision findSupervisionById(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        IndSupervisionPO po = supervisionMapper.selectOne(Wrappers.<IndSupervisionPO>lambdaQuery()
            .eq(IndSupervisionPO::getId, id)
            .eq(IndSupervisionPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1"));
        return IndGovernanceModelConverter.toSupervision(po);
    }

    @Override
    public void updateSupervision(IndSupervision supervision) {
        IndSupervisionPO po = IndGovernanceModelConverter.toSupervisionPO(supervision);
        po.setUpdateBy(IndWriteSupport.userId());
        po.setUpdateTime(IndWriteSupport.now());
        supervisionMapper.updateById(po);
    }

    /** 工单 + 流转步骤装配：一次查出全部 flow 再按 ticketId 分组，避免逐单查库 */
    private List<IndTicket> assemble(List<IndTicketPO> pos) {
        if (pos.isEmpty()) {
            return List.of();
        }
        List<String> ticketIds = pos.stream().map(IndTicketPO::getId).toList();
        List<IndTicketFlowPO> flowPos = flowMapper.selectList(Wrappers.<IndTicketFlowPO>lambdaQuery()
                .in(IndTicketFlowPO::getTicketId, ticketIds)
                .orderByAsc(IndTicketFlowPO::getSortNo));
        Map<String, List<IndTicketFlow>> flows = new java.util.HashMap<>();
        for (IndTicketFlowPO fp : flowPos) {
            IndTicketFlow f = new IndTicketFlow();
            f.setStep(fp.getStep());
            f.setActor(fp.getActor());
            f.setTime(fp.getFlowTime());
            f.setDone("1".equals(fp.getDone()));
            flows.computeIfAbsent(fp.getTicketId(), k -> new java.util.ArrayList<>()).add(f);
        }
        return pos.stream().map(po -> {
            IndTicket t = new IndTicket();
            t.setId(po.getId());
            t.setType(po.getType());
            t.setIndicatorId(po.getIndicatorId());
            t.setIndicatorName(po.getIndicatorName());
            t.setUnitId(po.getUnitId());
            t.setUnitName(po.getUnitName());
            t.setTitle(po.getTitle());
            t.setInitiator(po.getInitiator());
            t.setCreatedAt(po.getCreatedAt());
            t.setStatus(po.getStatus());
            t.setLevel(po.getLevel());
            t.setFeedback(po.getFeedback());
            t.setAwaitConfirm("1".equals(po.getAwaitConfirm()));
            t.setFlow(flows.getOrDefault(po.getId(), List.of()));
            return t;
        }).toList();
    }
}
