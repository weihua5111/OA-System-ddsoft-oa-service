package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndScenePO;

/**
 * 20261115-chenweihua
 * 监测场景 Mapper（ind_scene）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndSceneMapper extends BaseMapper<IndScenePO> {
}
