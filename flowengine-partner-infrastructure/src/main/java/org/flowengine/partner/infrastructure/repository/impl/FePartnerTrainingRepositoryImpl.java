package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTraining;
import org.flowengine.partner.domain.query.FePartnerTrainingQuery;
import org.flowengine.partner.domain.repository.FePartnerTrainingRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerTrainingPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerTrainingConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerTrainingMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 培训记录快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：排序字段 date 映射 training_date 列；owner/dept 范围由应用服务收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerTrainingRepositoryImpl implements FePartnerTrainingRepository {

    private final FePartnerTrainingMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerTrainingPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partner", FePartnerTrainingPO::getPartner),
            Map.entry("course", FePartnerTrainingPO::getCourse),
            Map.entry("score", FePartnerTrainingPO::getScore),
            Map.entry("certified", FePartnerTrainingPO::getCertified),
            Map.entry("date", FePartnerTrainingPO::getTrainingDate),
            Map.entry("createTime", FePartnerTrainingPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerTraining> selectPage(int pageNum, int pageSize, FePartnerTrainingQuery query) {
        LambdaQueryWrapper<FePartnerTrainingPO> wrapper = new LambdaQueryWrapper<FePartnerTrainingPO>()
                .eq(FePartnerTrainingPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerTrainingPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerTrainingPO::getDeptId, query.getDeptId())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerTrainingPO::getCourse, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerTrainingPO::getId, FePartnerTrainingPO::getCreateTime);
        Page<FePartnerTrainingPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerTrainingConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerTraining> selectByPartner(String partner) {
        if (partner == null || partner.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerTrainingPO> wrapper = new LambdaQueryWrapper<FePartnerTrainingPO>()
                .eq(FePartnerTrainingPO::getPartner, partner)
                .eq(FePartnerTrainingPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerTrainingPO::getCreateTime)
                .orderByDesc(FePartnerTrainingPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerTrainingConverter::toDomain).toList();
    }

    @Override
    public FePartnerTraining selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerTrainingPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTrainingPO::getId, id)
                .eq(FePartnerTrainingPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerTrainingConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerTraining entity) {
        FePartnerTrainingPO po = FePartnerTrainingConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerTraining entity) {
        return mapper.updateById(FePartnerTrainingConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerTrainingPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerTrainingPO::getId, ids)
                .eq(FePartnerTrainingPO::getDelFlag, NOT_DELETED)
                .set(FePartnerTrainingPO::getDelFlag, DELETED)
                .set(FePartnerTrainingPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}