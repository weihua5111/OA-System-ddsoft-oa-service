package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerFollow;
import org.flowengine.partner.domain.query.FePartnerFollowQuery;
import org.flowengine.partner.domain.repository.FePartnerFollowRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerFollowMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerFollowPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerFollowConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴跟进记录仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerFollowRepositoryImpl implements FePartnerFollowRepository {

    private final FePartnerFollowMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerFollowPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("createTime", FePartnerFollowPO::getCreateTime),
            Map.entry("followerName", FePartnerFollowPO::getFollowerName)
    );

    @Override
    public FePartnerFollow selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerFollowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerFollowPO::getId, id)
                .eq(FePartnerFollowPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerFollowConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerFollow> selectPage(int pageNum, int pageSize, FePartnerFollowQuery query,
                                                  List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerFollowPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerFollowPO::getId, FePartnerFollowPO::getCreateTime);
        Page<FePartnerFollowPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerFollowConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerFollow entity) {
        FePartnerFollowPO po = FePartnerFollowConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerFollow entity) {
        return mapper.updateById(FePartnerFollowConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerFollowPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerFollowPO::getId, ids)
                .eq(FePartnerFollowPO::getDelFlag, NOT_DELETED)
                .set(FePartnerFollowPO::getDelFlag, DELETED)
                .set(FePartnerFollowPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerFollow> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerFollowPO> wrapper = new LambdaQueryWrapper<FePartnerFollowPO>()
            .eq(FePartnerFollowPO::getPartnerId, partnerId)
            .eq(FePartnerFollowPO::getDelFlag, NOT_DELETED)
            .orderByAsc(FePartnerFollowPO::getCreateTime)
            .orderByAsc(FePartnerFollowPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerFollowConverter::toDomain).toList();
    }

    @Override
    public int reassignPartnerId(Long fromPartnerId, Long toPartnerId) {
        if (fromPartnerId == null || toPartnerId == null || fromPartnerId.equals(toPartnerId)) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerFollowPO> wrapper = new LambdaUpdateWrapper<FePartnerFollowPO>()
            .eq(FePartnerFollowPO::getPartnerId, fromPartnerId)
            .eq(FePartnerFollowPO::getDelFlag, NOT_DELETED)
            .set(FePartnerFollowPO::getPartnerId, toPartnerId)
            .set(FePartnerFollowPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FePartnerFollowPO> buildWrapper(FePartnerFollowQuery query,
                                                               List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerFollowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerFollowPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerFollowPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerFollowPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getFollowType()), FePartnerFollowPO::getFollowType, query.getFollowType())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerFollowPO::getContent, query.getKeyword())
                        .or().like(FePartnerFollowPO::getFollowerName, query.getKeyword()));
        return wrapper;
    }
}