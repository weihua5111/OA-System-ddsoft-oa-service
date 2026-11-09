package org.flowengine.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.system.domain.WecomServicesConfig;

/**
 * 企业微信服务页配置 Mapper。
 *
 * <p>只按固定主键做单条读写，无需 XML 与自定义 statement。</p>
 */
@Mapper
public interface WecomServicesConfigMapper extends BaseMapper<WecomServicesConfig> {
}
