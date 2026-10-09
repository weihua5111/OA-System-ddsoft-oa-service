package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvScenePO;

/**
 * 场景分类 Mapper。
 * 20261007-chenweihua：纯 CRUD，无非平凡 SQL，故不写注解 SQL。
 */
@Mapper
public interface FeRsvSceneMapper extends BaseMapper<FeRsvScenePO> {
}
