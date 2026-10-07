package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvPart;
import org.flowengine.reservation.domain.repository.FeRsvPartRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvPartMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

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
        LambdaQueryWrapper<FeRsvPart> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPart::getId, id)
                .eq(FeRsvPart::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public FeRsvPart selectByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvPart> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPart::getCode, code)
                .eq(FeRsvPart::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvPart> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvPart> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeRsvPart::getId, ids)
                .eq(FeRsvPart::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<FeRsvPart> selectPage(IPage<FeRsvPart> page, String status, String keyword) {
        LambdaQueryWrapper<FeRsvPart> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPart::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvPart::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvPart::getCode, keyword)
                        .or().like(FeRsvPart::getName, keyword)
                        .or().like(FeRsvPart::getSpec, keyword))
                .orderByAsc(FeRsvPart::getCode);
        return mapper.selectPage(page, wrapper);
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
        mapper.insert(part);
        return part.getId();
    }

    @Override
    public int update(FeRsvPart part) {
        return mapper.updateById(part);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvPart> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvPart::getId, id)
                .eq(FeRsvPart::getDelFlag, NOT_DELETED)
                .set(FeRsvPart::getDelFlag, DELETED)
                .set(FeRsvPart::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvPart> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPart::getCode, code)
                .eq(FeRsvPart::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeRsvPart::getId, excludeId);
        return mapper.selectCount(wrapper) > 0;
    }
}