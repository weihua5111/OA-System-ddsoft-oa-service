package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvBiPanelPO;

/**
 * BI 面板 Mapper。
 * 20261009-chenweihua：layout 是 jsonb 列，原先靠手写 XML 加 {@code ::jsonb} cast 写入。
 * 现改由 PO 上的 {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，
 * BaseMapper 单表能力即已覆盖，本接口不再声明任何手写方法。
 */
@Mapper
public interface FeRsvBiPanelMapper extends BaseMapper<FeRsvBiPanelPO> {
}
