package org.flowengine.configuration.infrastructure.configuration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.configuration.domain.model.configuration.entity.IndexSetting;
import org.flowengine.configuration.infrastructure.configuration.persistence.IndexSettingPO;

import java.util.List;

/**
 * 首页设置 Mapper 接口
 */
@Mapper
public interface IndexSettingMapper extends BaseMapper<IndexSettingPO> {

    /**
     * 查询所有首页设置
     */
    List<IndexSetting> selectAll();
}
