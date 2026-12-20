package org.flowengine.infrastructure.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.asset.persistence.AssetEventPO;

/**
 * 事件流水 Mapper。20261219-chenweihua：只继承 BaseMapper 的 insert/select，
 * 不声明任何 update/delete 方法，Append-only 在接口形状上不可绕开。
 */
@Mapper
public interface AssetEventMapper extends BaseMapper<AssetEventPO> {
}
