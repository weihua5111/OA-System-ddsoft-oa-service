package org.dromara.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;
import org.dromara.system.domain.SysDesignProject;
import org.dromara.system.domain.vo.SysDesignProjectVo;

/**
 * AI 设计项目 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignProjectMapper extends BaseMapperPlus<SysDesignProject, SysDesignProjectVo> {

}