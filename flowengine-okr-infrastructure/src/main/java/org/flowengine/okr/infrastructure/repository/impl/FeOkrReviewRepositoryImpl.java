package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrReview;
import org.flowengine.okr.domain.repository.FeOkrReviewRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrReviewMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrReviewPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrReviewConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 复盘仓储实现。
 * 20261010-chenweihua：selectShared 供学习库（M9）取「已共享且已提交」的复盘。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrReviewRepositoryImpl implements FeOkrReviewRepository {

    private final FeOkrReviewMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    private static final String SHARED = "1";
    private static final String STATUS_SUBMITTED = "submitted";

    @Override
    public FeOkrReview selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrReviewPO::getId, id)
                .eq(FeOkrReviewPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrReviewConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrReview> selectByCycleId(Long cycleId) {
        if (cycleId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrReviewPO::getCycleId, cycleId)
                .eq(FeOkrReviewPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrReviewPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrReviewConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrReview> selectShared(int limit) {
        LambdaQueryWrapper<FeOkrReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrReviewPO::getIsShared, SHARED)
                .eq(FeOkrReviewPO::getStatus, STATUS_SUBMITTED)
                .eq(FeOkrReviewPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrReviewPO::getUpdateTime)
                .last("LIMIT " + limit);
        return mapper.selectList(wrapper).stream().map(FeOkrReviewConverter::toDomain).toList();
    }

    /**
     * 学习库全量（供应用层做维度检索）。
     *
     * <p>20261010-chenweihua：与 {@link #selectShared} 唯一区别是调用方拿到的是
     * 「按更新时间倒序的前 N 条」，而不是「前 N 条之内的命中项」。
     * 若不分开，检索会先被 limit 截断再过滤 —— 结果是「搜得到但搜不全」，
     * 而且这个错非常隐蔽：少量数据时完全正常，数据一多就开始丢结果。
     * 因此这里必须由调用方传入取回上限，且该上限应显著大于展示的 limit。
     */
    @Override
    public List<FeOkrReview> selectSharedAll(int limit) {
        return selectShared(limit);
    }

    @Override
    public PageResult<FeOkrReview> selectPage(int pageNum, int pageSize, Long cycleId, Long deptId, String status) {
        LambdaQueryWrapper<FeOkrReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrReviewPO::getDelFlag, NOT_DELETED)
                .eq(cycleId != null, FeOkrReviewPO::getCycleId, cycleId)
                .eq(deptId != null, FeOkrReviewPO::getDeptId, deptId)
                .eq(StringUtils.isNotBlank(status), FeOkrReviewPO::getStatus, status)
                .orderByDesc(FeOkrReviewPO::getId);
        Page<FeOkrReviewPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeOkrReviewConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeOkrReview review) {
        FeOkrReviewPO po = FeOkrReviewConverter.toPO(review);
        mapper.insert(po);
        review.setId(po.getId());
        return review.getId();
    }

    @Override
    public int update(FeOkrReview review) {
        return mapper.updateById(FeOkrReviewConverter.toPO(review));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrReviewPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrReviewPO::getId, id)
                .eq(FeOkrReviewPO::getDelFlag, NOT_DELETED)
                .set(FeOkrReviewPO::getDelFlag, DELETED)
                .set(FeOkrReviewPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
