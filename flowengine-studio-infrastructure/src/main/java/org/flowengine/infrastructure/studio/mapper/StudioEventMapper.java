package org.flowengine.infrastructure.studio.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.infrastructure.studio.persistence.StudioEventPO;

/**
 * Studio 事件 Mapper
 *
 * <p>继承 BaseMapperPlus 而非原生 BaseMapper：批量保存事件要走 insertBatch，
 * 原生 BaseMapper 只有单条 insert，一次保存多个事件就是 N 次往返。
 */
@Mapper
public interface StudioEventMapper extends BaseMapperPlus<StudioEventPO, StudioEventPO> {
}
