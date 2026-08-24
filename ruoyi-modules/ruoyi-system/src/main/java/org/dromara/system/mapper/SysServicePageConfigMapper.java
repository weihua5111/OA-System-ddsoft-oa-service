package org.dromara.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;
import org.dromara.system.domain.SysServicePageConfig;
import org.dromara.system.domain.vo.SysServicePageConfigVo;

/**
 * 服务页配置 Mapper。
 */
@Mapper
public interface SysServicePageConfigMapper extends BaseMapperPlus<SysServicePageConfig, SysServicePageConfigVo> {
}
