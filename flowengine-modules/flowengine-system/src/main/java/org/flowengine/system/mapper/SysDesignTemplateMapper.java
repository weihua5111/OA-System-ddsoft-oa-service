package org.flowengine.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.system.domain.SysDesignTemplate;
import org.flowengine.system.domain.vo.SysDesignTemplateVo;

/**
 * 设计模板Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignTemplateMapper extends BaseMapperPlus<SysDesignTemplate, SysDesignTemplateVo> {

}
