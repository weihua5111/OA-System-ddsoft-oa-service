package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvBiPanel;
import org.flowengine.reservation.domain.repository.FeRsvBiPanelRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvBiPanelMapper;
import org.springframework.stereotype.Repository;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvBiPanelConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvBiPanelPO;

/**
 * BI 面板仓储实现。
 * 20261009-chenweihua：layout 是 jsonb 列，原先靠 XML 手写 {@code ::jsonb} cast。
 * 现改由 PO 上的 {@code @TableField(typeHandler = JsonbTypeHandler.class)} 承担，
 * 写路径回到 MP 自动 insert/updateById（规范 §5.7 零 XML）。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvBiPanelRepositoryImpl implements FeRsvBiPanelRepository {

    private final FeRsvBiPanelMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public FeRsvBiPanel selectById(Long id) {
        return id == null ? null : FeRsvBiPanelConverter.toDomain(mapper.selectById(id));
    }

    @Override
    public FeRsvBiPanel selectByCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return FeRsvBiPanelConverter.toDomain(mapper.selectOne(new LambdaQueryWrapper<FeRsvBiPanelPO>()
                .eq(FeRsvBiPanelPO::getCode, code)
                .eq(FeRsvBiPanelPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1")));
    }

    @Override
    public int insert(FeRsvBiPanel panel) {
        return mapper.insert(FeRsvBiPanelConverter.toPO(panel));
    }

    @Override
    public int update(FeRsvBiPanel panel) {
        return mapper.updateById(FeRsvBiPanelConverter.toPO(panel));
    }

    @Override
    public int deleteById(Long id) {
        // 显式逻辑删除（同 Portal 约定）
        FeRsvBiPanel row = new FeRsvBiPanel().setId(id).setDelFlag("1");
        int n = mapper.updateById(FeRsvBiPanelConverter.toPO(row));
        return n;
    }
}
