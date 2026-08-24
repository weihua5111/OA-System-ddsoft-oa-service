package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.WeiboConfigEntity;

/**
 * 微博配置Mapper
 */
@Mapper
public interface WeiboConfigMapper extends BaseMapper<WeiboConfigEntity> {
}
