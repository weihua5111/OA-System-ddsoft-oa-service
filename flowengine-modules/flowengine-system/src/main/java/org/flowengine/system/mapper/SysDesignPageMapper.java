package org.flowengine.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.system.domain.SysDesignPage;
import org.flowengine.system.domain.vo.SysDesignPageVo;

/**
 * 设计页面Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignPageMapper extends BaseMapperPlus<SysDesignPage, SysDesignPageVo> {

}
