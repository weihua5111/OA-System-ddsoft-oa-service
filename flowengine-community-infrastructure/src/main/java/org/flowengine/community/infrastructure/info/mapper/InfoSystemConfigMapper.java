package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.info.persistence.InfoSystemConfigPO;

/**
 * 信息系统配置 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoSystemConfigMapper extends BaseMapper<InfoSystemConfigPO> {
}
