package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndSceneFollowPO;

/**
 * 20261115-chenweihua
 * 场景关注 Mapper（ind_scene_follow）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndSceneFollowMapper extends BaseMapper<IndSceneFollowPO> {
}
