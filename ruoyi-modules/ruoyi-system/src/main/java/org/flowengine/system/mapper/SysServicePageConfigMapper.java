package org.flowengine.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.system.domain.SysServicePageConfig;
import org.flowengine.system.domain.vo.SysServicePageConfigVo;

/**
 * 服务页配置 Mapper。
 */
@Mapper
public interface SysServicePageConfigMapper extends BaseMapperPlus<SysServicePageConfig, SysServicePageConfigVo> {
}
