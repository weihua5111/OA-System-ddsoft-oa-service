package org.dromara.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;
import org.dromara.system.domain.SysDesignTemplate;
import org.dromara.system.domain.vo.SysDesignTemplateVo;

/**
 * 设计模板Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignTemplateMapper extends BaseMapperPlus<SysDesignTemplate, SysDesignTemplateVo> {

}
