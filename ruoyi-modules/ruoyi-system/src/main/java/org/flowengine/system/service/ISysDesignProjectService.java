package org.flowengine.system.service;

import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.bo.SysDesignProjectBo;
import org.flowengine.system.domain.vo.SysDesignProjectVo;

import java.util.List;

/**
 * AI 设计项目服务接口
 *
 * @author 陈伟华
 */
public interface ISysDesignProjectService {

    /** 新建项目 */
    R<SysDesignProjectVo> create(SysDesignProjectBo bo);

    /** 更新项目 */
    R<SysDesignProjectVo> update(SysDesignProjectBo bo);

    /** 删除项目（软删除） */
    R<Void> delete(String id);

    /** 获取项目详情 */
    R<SysDesignProjectVo> getById(String id);

    /** 获取我的项目列表 */
    R<List<SysDesignProjectVo>> list();
}