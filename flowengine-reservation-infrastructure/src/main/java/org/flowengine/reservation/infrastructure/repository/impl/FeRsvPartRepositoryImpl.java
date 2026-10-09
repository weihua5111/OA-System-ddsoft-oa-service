package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPart;
import org.flowengine.reservation.domain.repository.FeRsvPartRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvPartMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPartPO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvPartConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 配件 / 耗材仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvPartRepositoryImpl implements FeRsvPartRepository {

    private final FeRsvPartMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeRsvPart selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvPartPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPartPO::getId, id)
                .eq(FeRsvPartPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvPartConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeRsvPart selectByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvPartPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPartPO::getCode, code)
                .eq(FeRsvPartPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvPartConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvPart> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvPartPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeRsvPartPO::getId, ids)
                .eq(FeRsvPartPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeRsvPartConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeRsvPart> selectPage(int pageNum, int pageSize, String status, String keyword) {
        LambdaQueryWrapper<FeRsvPartPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPartPO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvPartPO::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvPartPO::getCode, keyword)
                        .or().like(FeRsvPartPO::getName, keyword)
                        .or().like(FeRsvPartPO::getSpec, keyword))
                .orderByAsc(FeRsvPartPO::getCode);
        Page<FeRsvPartPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvPartConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public int decreaseStock(Long id, int count) {
        if (id == null || count <= 0) {
            return 0;
        }
        return mapper.decreaseStock(id, count);
    }

    @Override
    public Long insert(FeRsvPart part) {
        FeRsvPartPO _po = FeRsvPartConverter.toPO(part);
        mapper.insert(_po);
        part.setId(_po.getId());
        return part.getId();
    }

    @Override
    public int update(FeRsvPart part) {
        return mapper.updateById(FeRsvPartConverter.toPO(part));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvPartPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvPartPO::getId, id)
                .eq(FeRsvPartPO::getDelFlag, NOT_DELETED)
                .set(FeRsvPartPO::getDelFlag, DELETED)
                .set(FeRsvPartPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvPartConverter.toPO(null), wrapper);
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvPartPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPartPO::getCode, code)
                .eq(FeRsvPartPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeRsvPartPO::getId, excludeId);
        return mapper.selectCount(wrapper) > 0;
    }
}
