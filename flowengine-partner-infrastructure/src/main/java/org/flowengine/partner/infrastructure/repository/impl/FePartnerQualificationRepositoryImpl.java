package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.query.FePartnerQualificationQuery;
import org.flowengine.partner.domain.repository.FePartnerQualificationRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerQualificationMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerQualificationPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerQualificationConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴资质证照仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerQualificationRepositoryImpl implements FePartnerQualificationRepository {

    private final FePartnerQualificationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerQualificationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("qualName", FePartnerQualificationPO::getQualName),
            Map.entry("expireDate", FePartnerQualificationPO::getExpireDate),
            Map.entry("createTime", FePartnerQualificationPO::getCreateTime)
    );

    @Override
    public FePartnerQualification selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerQualificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQualificationPO::getId, id)
                .eq(FePartnerQualificationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerQualificationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerQualification> selectPage(int pageNum, int pageSize, FePartnerQualificationQuery query,
                                                         List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerQualificationPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerQualificationPO::getId, FePartnerQualificationPO::getCreateTime);
        Page<FePartnerQualificationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerQualificationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerQualification entity) {
        FePartnerQualificationPO po = FePartnerQualificationConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerQualification entity) {
        return mapper.updateById(FePartnerQualificationConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerQualificationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerQualificationPO::getId, ids)
                .eq(FePartnerQualificationPO::getDelFlag, NOT_DELETED)
                .set(FePartnerQualificationPO::getDelFlag, DELETED)
                .set(FePartnerQualificationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerQualification> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerQualificationPO> wrapper = new LambdaQueryWrapper<FePartnerQualificationPO>()
            .eq(FePartnerQualificationPO::getPartnerId, partnerId)
            .eq(FePartnerQualificationPO::getDelFlag, NOT_DELETED)
            .orderByAsc(FePartnerQualificationPO::getCreateTime)
            .orderByAsc(FePartnerQualificationPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerQualificationConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerQualification> selectByPartnerIds(List<Long> partnerIds) {
        LambdaQueryWrapper<FePartnerQualificationPO> wrapper = new LambdaQueryWrapper<FePartnerQualificationPO>()
            .eq(FePartnerQualificationPO::getDelFlag, NOT_DELETED)
            .in(partnerIds != null, FePartnerQualificationPO::getPartnerId, partnerIds)
            .orderByAsc(FePartnerQualificationPO::getCreateTime)
            .orderByAsc(FePartnerQualificationPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerQualificationConverter::toDomain).toList();
    }

    @Override
    public int reassignPartnerId(Long fromPartnerId, Long toPartnerId) {
        if (fromPartnerId == null || toPartnerId == null || fromPartnerId.equals(toPartnerId)) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerQualificationPO> wrapper = new LambdaUpdateWrapper<FePartnerQualificationPO>()
            .eq(FePartnerQualificationPO::getPartnerId, fromPartnerId)
            .eq(FePartnerQualificationPO::getDelFlag, NOT_DELETED)
            .set(FePartnerQualificationPO::getPartnerId, toPartnerId)
            .set(FePartnerQualificationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FePartnerQualificationPO> buildWrapper(FePartnerQualificationQuery query,
                                                                      List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerQualificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQualificationPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerQualificationPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerQualificationPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerQualificationPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerQualificationPO::getQualName, query.getKeyword())
                        .or().like(FePartnerQualificationPO::getCertNo, query.getKeyword())
                        .or().like(FePartnerQualificationPO::getIssueOrg, query.getKeyword()));
        return wrapper;
    }
}
