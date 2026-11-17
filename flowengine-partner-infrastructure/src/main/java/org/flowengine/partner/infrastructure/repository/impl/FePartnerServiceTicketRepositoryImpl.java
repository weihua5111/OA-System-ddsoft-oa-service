package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.flowengine.partner.domain.repository.FePartnerServiceTicketRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerServiceTicketPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerServiceTicketConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerServiceTicketMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 服务工单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：契约 list 无筛选参数，selectPage 不带 query；
 * 无归属列，不做 owner 收敛（服务流转跨部门，§5.13）。
 * selectAlive 仅供知识库引用次数聚合，不用于 list 端点。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerServiceTicketRepositoryImpl implements FePartnerServiceTicketRepository {

    private final FePartnerServiceTicketMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerServiceTicketPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("ticketNo", FePartnerServiceTicketPO::getTicketNo),
            Map.entry("status", FePartnerServiceTicketPO::getStatus),
            Map.entry("priority", FePartnerServiceTicketPO::getPriority),
            Map.entry("createdAt", FePartnerServiceTicketPO::getCreatedAt),
            Map.entry("createTime", FePartnerServiceTicketPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerServiceTicket> selectPage(int pageNum, int pageSize) {
        LambdaQueryWrapper<FePartnerServiceTicketPO> wrapper = new LambdaQueryWrapper<FePartnerServiceTicketPO>()
                .eq(FePartnerServiceTicketPO::getDelFlag, NOT_DELETED);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerServiceTicketPO::getId, FePartnerServiceTicketPO::getCreateTime);
        Page<FePartnerServiceTicketPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerServiceTicketConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerServiceTicket selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerServiceTicketPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerServiceTicketPO::getId, id)
                .eq(FePartnerServiceTicketPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerServiceTicketConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerServiceTicket entity) {
        FePartnerServiceTicketPO po = FePartnerServiceTicketConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerServiceTicket entity) {
        return mapper.updateById(FePartnerServiceTicketConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerServiceTicketPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerServiceTicketPO::getId, ids)
                .eq(FePartnerServiceTicketPO::getDelFlag, NOT_DELETED)
                .set(FePartnerServiceTicketPO::getDelFlag, DELETED)
                .set(FePartnerServiceTicketPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerServiceTicket> selectAlive() {
        LambdaQueryWrapper<FePartnerServiceTicketPO> wrapper = new LambdaQueryWrapper<FePartnerServiceTicketPO>()
                .eq(FePartnerServiceTicketPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerServiceTicketPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerServiceTicketConverter::toDomain).toList();
    }
}