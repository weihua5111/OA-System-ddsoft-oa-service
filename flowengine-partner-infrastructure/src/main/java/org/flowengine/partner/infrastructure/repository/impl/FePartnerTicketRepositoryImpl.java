package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTicket;
import org.flowengine.partner.domain.query.FePartnerTicketQuery;
import org.flowengine.partner.domain.repository.FePartnerTicketRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerTicketPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerTicketConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerTicketMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 工单快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerTicketRepositoryImpl implements FePartnerTicketRepository {

    private final FePartnerTicketMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerTicketPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partner", FePartnerTicketPO::getPartner),
            Map.entry("type", FePartnerTicketPO::getType),
            Map.entry("title", FePartnerTicketPO::getTitle),
            Map.entry("priority", FePartnerTicketPO::getPriority),
            Map.entry("status", FePartnerTicketPO::getStatus),
            Map.entry("assignee", FePartnerTicketPO::getAssignee),
            Map.entry("createTime", FePartnerTicketPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerTicket> selectPage(int pageNum, int pageSize, FePartnerTicketQuery query) {
        LambdaQueryWrapper<FePartnerTicketPO> wrapper = new LambdaQueryWrapper<FePartnerTicketPO>()
                .eq(FePartnerTicketPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerTicketPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerTicketPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getPriority()), FePartnerTicketPO::getPriority, query.getPriority())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerTicketPO::getStatus, query.getStatus())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerTicketPO::getTitle, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerTicketPO::getId, FePartnerTicketPO::getCreateTime);
        Page<FePartnerTicketPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerTicketConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerTicket selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerTicketPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTicketPO::getId, id)
                .eq(FePartnerTicketPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerTicketConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerTicket entity) {
        FePartnerTicketPO po = FePartnerTicketConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerTicket entity) {
        return mapper.updateById(FePartnerTicketConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerTicketPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerTicketPO::getId, ids)
                .eq(FePartnerTicketPO::getDelFlag, NOT_DELETED)
                .set(FePartnerTicketPO::getDelFlag, DELETED)
                .set(FePartnerTicketPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}