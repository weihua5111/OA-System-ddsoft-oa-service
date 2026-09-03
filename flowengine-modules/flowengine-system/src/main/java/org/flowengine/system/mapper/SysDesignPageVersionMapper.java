package org.flowengine.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.system.domain.SysDesignPageVersion;
import org.flowengine.system.domain.vo.SysDesignPageVersionVo;

/**
 * 设计页面版本Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignPageVersionMapper extends BaseMapperPlus<SysDesignPageVersion, SysDesignPageVersionVo> {

}
