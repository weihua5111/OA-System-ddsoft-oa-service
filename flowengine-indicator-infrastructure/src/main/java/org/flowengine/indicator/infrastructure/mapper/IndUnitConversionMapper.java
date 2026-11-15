package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndUnitConversionPO;

/**
 * 20261115-chenweihua
 * 单位换算 Mapper。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndUnitConversionMapper extends BaseMapper<IndUnitConversionPO> {
}