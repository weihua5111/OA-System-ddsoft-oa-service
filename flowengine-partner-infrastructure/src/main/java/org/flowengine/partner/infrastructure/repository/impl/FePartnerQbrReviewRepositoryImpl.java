package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerQbrReview;
import org.flowengine.partner.domain.query.FePartnerQbrReviewQuery;
import org.flowengine.partner.domain.repository.FePartnerQbrReviewRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerQbrReviewPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerQbrReviewConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerQbrReviewMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴 QBR 评审仓储实现。
 * 20261116-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerQbrReviewRepositoryImpl implements FePartnerQbrReviewRepository {

    private final FePartnerQbrReviewMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerQbrReviewPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("reviewDate", FePartnerQbrReviewPO::getReviewDate),
            Map.entry("score", FePartnerQbrReviewPO::getScore),
            Map.entry("createTime", FePartnerQbrReviewPO::getCreateTime)
    );

    @Override
    public FePartnerQbrReview selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerQbrReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQbrReviewPO::getId, id)
                .eq(FePartnerQbrReviewPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerQbrReviewConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerQbrReview> selectPage(int pageNum, int pageSize, FePartnerQbrReviewQuery query,
                                                     List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerQbrReviewPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerQbrReviewPO::getId, FePartnerQbrReviewPO::getCreateTime);
        Page<FePartnerQbrReviewPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerQbrReviewConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerQbrReview entity) {
        FePartnerQbrReviewPO po = FePartnerQbrReviewConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerQbrReview entity) {
        return mapper.updateById(FePartnerQbrReviewConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerQbrReviewPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerQbrReviewPO::getId, ids)
                .eq(FePartnerQbrReviewPO::getDelFlag, NOT_DELETED)
                .set(FePartnerQbrReviewPO::getDelFlag, DELETED)
                .set(FePartnerQbrReviewPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerQbrReview> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerQbrReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQbrReviewPO::getPartnerId, partnerId)
                .eq(FePartnerQbrReviewPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerQbrReviewPO::getCreateTime)
                .orderByAsc(FePartnerQbrReviewPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerQbrReviewConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<FePartnerQbrReviewPO> buildWrapper(FePartnerQbrReviewQuery query,
                                                                  List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerQbrReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQbrReviewPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerQbrReviewPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerQbrReviewPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerQbrReviewPO::getPeriod, query.getPeriod())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerQbrReviewPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerQbrReviewPO::getAttendees, query.getKeyword())
                        .or().like(FePartnerQbrReviewPO::getSummary, query.getKeyword()));
        return wrapper;
    }
}
