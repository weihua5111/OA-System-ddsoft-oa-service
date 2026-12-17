package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioTemplatePO;

/**
 * 20261216-chenweihua-Studio 本地模板 Mapper。
 */
@Mapper
public interface StudioTemplateMapper extends BaseMapper<StudioTemplatePO> {
}
