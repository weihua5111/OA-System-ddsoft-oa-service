package org.dromara.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;
import org.dromara.system.domain.SysDesignPageVersion;
import org.dromara.system.domain.vo.SysDesignPageVersionVo;

/**
 * 设计页面版本Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignPageVersionMapper extends BaseMapperPlus<SysDesignPageVersion, SysDesignPageVersionVo> {

}
