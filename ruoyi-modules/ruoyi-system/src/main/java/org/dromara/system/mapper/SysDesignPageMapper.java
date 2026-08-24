package org.dromara.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;
import org.dromara.system.domain.SysDesignPage;
import org.dromara.system.domain.vo.SysDesignPageVo;

/**
 * 设计页面Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignPageMapper extends BaseMapperPlus<SysDesignPage, SysDesignPageVo> {

}
