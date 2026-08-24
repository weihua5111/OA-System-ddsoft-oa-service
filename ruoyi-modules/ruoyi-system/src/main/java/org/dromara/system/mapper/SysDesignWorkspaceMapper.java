package org.dromara.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;
import org.dromara.system.domain.SysDesignWorkspace;
import org.dromara.system.domain.vo.SysDesignWorkspaceVo;

/**
 * 设计工作空间Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignWorkspaceMapper extends BaseMapperPlus<SysDesignWorkspace, SysDesignWorkspaceVo> {

}
