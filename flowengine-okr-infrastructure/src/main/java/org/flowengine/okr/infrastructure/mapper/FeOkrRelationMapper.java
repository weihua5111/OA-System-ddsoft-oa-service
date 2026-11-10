package org.flowengine.okr.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrRelationPO;

/**
 * OKR 通用关联 Mapper。
 * <p>20261110-chenweihua：全部查询走 LambdaQueryWrapper，无自定义 SQL、无 XML（本模块惯例）。
 */
@Mapper
public interface FeOkrRelationMapper extends BaseMapper<FeOkrRelationPO> {
}
