package org.flowengine.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.system.domain.SysDesignProject;
import org.flowengine.system.domain.vo.SysDesignProjectVo;

/**
 * AI 设计项目 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignProjectMapper extends BaseMapperPlus<SysDesignProject, SysDesignProjectVo> {

}