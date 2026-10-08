package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvBiPanel;
import org.flowengine.reservation.domain.repository.FeRsvBiPanelRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvBiPanelMapper;
import org.springframework.stereotype.Repository;

/**
 * BI 面板仓储实现。layout jsonb 走手写 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvBiPanelRepositoryImpl implements FeRsvBiPanelRepository {

    private final FeRsvBiPanelMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public FeRsvBiPanel selectById(Long id) {
        return id == null ? null : mapper.selectById(id);
    }

    @Override
    public FeRsvBiPanel selectByCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<FeRsvBiPanel>()
                .eq(FeRsvBiPanel::getCode, code)
                .eq(FeRsvBiPanel::getDelFlag, NOT_DELETED)
                .last("LIMIT 1"));
    }

    @Override
    public int insert(FeRsvBiPanel panel) {
        return mapper.insertWithJsonb(panel);
    }

    @Override
    public int update(FeRsvBiPanel panel) {
        return mapper.updateWithJsonb(panel);
    }

    @Override
    public int deleteById(Long id) {
        // 显式逻辑删除（同 Portal 约定）
        FeRsvBiPanel row = new FeRsvBiPanel().setId(id).setDelFlag("1");
        int n = mapper.updateById(row);
        return n;
    }
}
