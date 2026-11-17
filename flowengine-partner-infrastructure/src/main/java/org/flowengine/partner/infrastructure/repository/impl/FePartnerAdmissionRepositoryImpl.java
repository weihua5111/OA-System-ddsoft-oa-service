package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.domain.query.FePartnerAdmissionQuery;
import org.flowengine.partner.domain.repository.FePartnerAdmissionRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerAdmissionMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerAdmissionPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerAdmissionConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴准入申请仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all，含孤儿申请）；
 * 非超管收敛后 partner_id 为空的孤儿申请自然被排除。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerAdmissionRepositoryImpl implements FePartnerAdmissionRepository {

    private final FePartnerAdmissionMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerAdmissionPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("submitDate", FePartnerAdmissionPO::getSubmitDate),
            Map.entry("admissionNo", FePartnerAdmissionPO::getAdmissionNo),
            Map.entry("createTime", FePartnerAdmissionPO::getCreateTime)
    );

    @Override
    public FePartnerAdmission selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerAdmissionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerAdmissionPO::getId, id)
                .eq(FePartnerAdmissionPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerAdmissionConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerAdmission> selectPage(int pageNum, int pageSize, FePartnerAdmissionQuery query,
                                                     List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerAdmissionPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerAdmissionPO::getId, FePartnerAdmissionPO::getCreateTime);
        Page<FePartnerAdmissionPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerAdmissionConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerAdmission entity) {
        FePartnerAdmissionPO po = FePartnerAdmissionConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerAdmission entity) {
        return mapper.updateById(FePartnerAdmissionConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerAdmissionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerAdmissionPO::getId, ids)
                .eq(FePartnerAdmissionPO::getDelFlag, NOT_DELETED)
                .set(FePartnerAdmissionPO::getDelFlag, DELETED)
                .set(FePartnerAdmissionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerAdmission> selectByPartnerIds(List<Long> partnerIds) {
        LambdaQueryWrapper<FePartnerAdmissionPO> wrapper = new LambdaQueryWrapper<FePartnerAdmissionPO>()
            .eq(FePartnerAdmissionPO::getDelFlag, NOT_DELETED)
            .in(partnerIds != null, FePartnerAdmissionPO::getPartnerId, partnerIds)
            .orderByAsc(FePartnerAdmissionPO::getCreateTime)
            .orderByAsc(FePartnerAdmissionPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerAdmissionConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<FePartnerAdmissionPO> buildWrapper(FePartnerAdmissionQuery query,
                                                                  List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerAdmissionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerAdmissionPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerAdmissionPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerAdmissionPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerAdmissionPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getRoleType()), FePartnerAdmissionPO::getRoleType, query.getRoleType())
                .eq(StringUtils.isNotBlank(query.getSource()), FePartnerAdmissionPO::getSource, query.getSource())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerAdmissionPO::getPartnerName, query.getKeyword())
                        .or().like(FePartnerAdmissionPO::getAdmissionNo, query.getKeyword()));
        return wrapper;
    }
}