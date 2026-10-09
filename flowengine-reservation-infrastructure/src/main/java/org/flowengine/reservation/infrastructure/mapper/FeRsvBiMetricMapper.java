package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvBiMetricPO;

/**
 * BI 指标配置 Mapper。
 * 20261009-chenweihua：params 是 jsonb 列，原先靠手写 XML 加 {@code ::jsonb} cast 写入。
 * 现改由 PO 上的 {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理
 * （handler 以 {@code setObject(i, v, Types.OTHER)} 绑定，PG 收到 unknown 才隐式转 jsonb，
 * 已在本机 PG 18 实测），BaseMapper 单表能力即已覆盖，本接口不再声明任何手写方法。
 */
@Mapper
public interface FeRsvBiMetricMapper extends BaseMapper<FeRsvBiMetricPO> {
}
