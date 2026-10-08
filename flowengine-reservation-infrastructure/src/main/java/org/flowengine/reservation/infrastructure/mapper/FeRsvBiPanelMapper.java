package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.domain.entity.FeRsvBiPanel;

/**
 * BI 面板 Mapper。layout jsonb 手写 SQL。
 */
@Mapper
public interface FeRsvBiPanelMapper extends BaseMapper<FeRsvBiPanel> {

    int insertWithJsonb(@Param("p") FeRsvBiPanel panel);

    int updateWithJsonb(@Param("p") FeRsvBiPanel panel);
}
