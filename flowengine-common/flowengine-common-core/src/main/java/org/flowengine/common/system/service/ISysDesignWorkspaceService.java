package org.flowengine.common.system.service;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.system.domain.bo.SysDesignWorkspaceBo;
import org.flowengine.common.system.domain.vo.SysDesignWorkspaceVo;

import java.util.List;

/**
 * 设计工作空间Service接口
 *
 * @author Michelle.Chung
 */
public interface ISysDesignWorkspaceService {

    /**
     * 根据ID查询设计工作空间
     */
    SysDesignWorkspaceVo selectDesignWorkspaceById(Long workspaceId);

    /**
     * 查询设计工作空间列表
     */
    List<SysDesignWorkspaceVo> selectDesignWorkspaceList(SysDesignWorkspaceVo vo);

    /**
     * 新增设计工作空间
     */
    int insertDesignWorkspace(SysDesignWorkspaceVo vo);

    /**
     * 修改设计工作空间
     */
    int updateDesignWorkspace(SysDesignWorkspaceVo vo);

    /**
     * 删除设计工作空间
     */
    int deleteDesignWorkspaceById(Long workspaceId);

    /**
     * 批量删除设计工作空间
     */
    int deleteDesignWorkspaceByIds(List<Long> workspaceIds);

    /**
     * 获取或创建工作空间
     */
    R<SysDesignWorkspaceVo> getOrCreate(Long userId);

    /**
     * 保存或更新工作空间
     */
    void saveOrUpdate(Long userId, SysDesignWorkspaceBo bo);
}
