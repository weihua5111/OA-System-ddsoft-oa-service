package org.flowengine.infrastructure.studio.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.infrastructure.studio.persistence.StudioPagePO;

/**
 * Studio 页面 Mapper
 *
 * <p>继承 BaseMapperPlus 而非原生 BaseMapper：协作压实写脏页要落到 updateBatchById，
 * 原生 BaseMapper 只有单条 updateById，逐页写会把压实放大成 N 次往返。
 */
@Mapper
public interface StudioPageMapper extends BaseMapperPlus<StudioPagePO, StudioPagePO> {
}
