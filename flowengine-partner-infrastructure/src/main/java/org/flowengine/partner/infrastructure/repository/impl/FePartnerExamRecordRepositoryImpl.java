package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.domain.query.FePartnerExamRecordQuery;
import org.flowengine.partner.domain.repository.FePartnerExamRecordRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerExamRecordPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerExamRecordConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerExamRecordMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 考试记录仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：治理视图跨伙伴（无归属列）；selectByPartnerAndCourse 供 attempt 累加与已通过判定；
 * selectAlive 供指标统计。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerExamRecordRepositoryImpl implements FePartnerExamRecordRepository {

    private final FePartnerExamRecordMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerExamRecordPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("examAt", FePartnerExamRecordPO::getExamAt),
            Map.entry("score", FePartnerExamRecordPO::getScore),
            Map.entry("attempt", FePartnerExamRecordPO::getAttempt),
            Map.entry("createTime", FePartnerExamRecordPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerExamRecord> selectPage(int pageNum, int pageSize, FePartnerExamRecordQuery query) {
        LambdaQueryWrapper<FePartnerExamRecordPO> wrapper = new LambdaQueryWrapper<FePartnerExamRecordPO>()
                .eq(FePartnerExamRecordPO::getDelFlag, NOT_DELETED);
        if (query != null) {
            wrapper.eq(query.getPartnerId() != null, FePartnerExamRecordPO::getPartnerId, query.getPartnerId())
                    .eq(query.getCourseId() != null, FePartnerExamRecordPO::getCourseId, query.getCourseId());
        }
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerExamRecordPO::getId, FePartnerExamRecordPO::getCreateTime);
        Page<FePartnerExamRecordPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerExamRecordConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerExamRecord selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerExamRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerExamRecordPO::getId, id)
                .eq(FePartnerExamRecordPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerExamRecordConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerExamRecord> selectByPartnerAndCourse(Long partnerId, Long courseId) {
        LambdaQueryWrapper<FePartnerExamRecordPO> wrapper = new LambdaQueryWrapper<FePartnerExamRecordPO>()
                .eq(FePartnerExamRecordPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerExamRecordPO::getPartnerId, partnerId)
                .eq(FePartnerExamRecordPO::getCourseId, courseId)
                .orderByAsc(FePartnerExamRecordPO::getAttempt);
        return mapper.selectList(wrapper).stream().map(FePartnerExamRecordConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerExamRecord> selectAlive() {
        LambdaQueryWrapper<FePartnerExamRecordPO> wrapper = new LambdaQueryWrapper<FePartnerExamRecordPO>()
                .eq(FePartnerExamRecordPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerExamRecordPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerExamRecordConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerExamRecord entity) {
        FePartnerExamRecordPO po = FePartnerExamRecordConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerExamRecord entity) {
        return mapper.updateById(FePartnerExamRecordConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerExamRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerExamRecordPO::getId, ids)
                .eq(FePartnerExamRecordPO::getDelFlag, NOT_DELETED)
                .set(FePartnerExamRecordPO::getDelFlag, DELETED)
                .set(FePartnerExamRecordPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}