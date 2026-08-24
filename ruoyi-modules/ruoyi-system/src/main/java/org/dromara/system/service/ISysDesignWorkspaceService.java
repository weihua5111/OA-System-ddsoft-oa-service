package org.dromara.system.service;

import org.dromara.common.core.domain.R;
import org.dromara.system.domain.bo.SysDesignWorkspaceBo;
import org.dromara.system.domain.vo.SysDesignWorkspaceVo;

import java.util.List;

/**
 * 设计工作空间服务接口
 *
 * @author 陈伟华
 */
public interface ISysDesignWorkspaceService {

    /**
     * 保存工作空间
     */
    R<SysDesignWorkspaceVo> save(SysDesignWorkspaceBo bo);

    /**
     * 获取工作空间详情
     */
    R<SysDesignWorkspaceVo> getById(String id);

    /**
     * 删除工作空间
     */
    R<Void> deleteById(String id);

    /**
     * 获取我的工作空间列表
     */
    R<List<SysDesignWorkspaceVo>> getMyWorkspaces();

    /**
     * 获取用户的工作空间列表
     */
    R<List<SysDesignWorkspaceVo>> getByUserId(Long userId);

    /**
     * 获取或创建工作空间
     */
    R<SysDesignWorkspaceVo> getOrCreate(Long userId);

    /**
     * 保存或更新工作空间
     */
    R<SysDesignWorkspaceVo> saveOrUpdate(Long userId, SysDesignWorkspaceBo bo);
}