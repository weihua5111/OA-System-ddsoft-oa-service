package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvBiPanel;

/**
 * BI 面板仓储。P5。
 */
public interface FeRsvBiPanelRepository {

    FeRsvBiPanel selectById(Long id);

    /** 按 code 查（大屏 URL 传 code 或 id 皆可落到这里） */
    FeRsvBiPanel selectByCode(String code);

    /** 新增（layout jsonb 手写 SQL） */
    int insert(FeRsvBiPanel panel);

    /** 更新（layout jsonb 手写 SQL） */
    int update(FeRsvBiPanel panel);

    /** 逻辑删除 */
    int deleteById(Long id);
}
