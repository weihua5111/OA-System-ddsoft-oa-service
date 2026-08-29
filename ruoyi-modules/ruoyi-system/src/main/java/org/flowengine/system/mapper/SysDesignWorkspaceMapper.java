package org.flowengine.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.system.domain.SysDesignWorkspace;
import org.flowengine.system.domain.vo.SysDesignWorkspaceVo;

/**
 * 设计工作空间Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface SysDesignWorkspaceMapper extends BaseMapperPlus<SysDesignWorkspace, SysDesignWorkspaceVo> {

}
