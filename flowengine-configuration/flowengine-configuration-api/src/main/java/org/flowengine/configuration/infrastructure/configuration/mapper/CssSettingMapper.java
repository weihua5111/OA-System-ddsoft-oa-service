package org.flowengine.configuration.infrastructure.configuration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.configuration.domain.model.configuration.entity.CssSetting;

/**
 * 20260823-陈伟华-自定义皮肤配置 Mapper
 */
@Mapper
public interface CssSettingMapper extends BaseMapper<CssSetting> {
}