package org.flowengine.common.system.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.system.domain.bo.SysDesignWorkspaceBo;
import org.flowengine.common.system.domain.vo.SysDesignWorkspaceVo;
import org.flowengine.common.system.service.ISysDesignWorkspaceService;

import java.util.List;

/**
 * 设计工作空间Service实现（存根）
 *
 * <p>此类为 FlowEngine 系统的 Workspace 服务桩实现，仅用于编译兼容性。
 * 实际的 Workspace 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class SysDesignWorkspaceServiceImpl implements ISysDesignWorkspaceService {

    @Override
    public SysDesignWorkspaceVo selectDesignWorkspaceById(Long workspaceId) {
        return null;
    }

    @Override
    public List<SysDesignWorkspaceVo> selectDesignWorkspaceList(SysDesignWorkspaceVo vo) {
        return List.of();
    }

    @Override
    public int insertDesignWorkspace(SysDesignWorkspaceVo vo) {
        return 0;
    }

    @Override
    public int updateDesignWorkspace(SysDesignWorkspaceVo vo) {
        return 0;
    }

    @Override
    public int deleteDesignWorkspaceById(Long workspaceId) {
        return 0;
    }

    @Override
    public int deleteDesignWorkspaceByIds(List<Long> workspaceIds) {
        return 0;
    }

    @Override
    public R<SysDesignWorkspaceVo> getOrCreate(Long userId) {
        return R.ok();
    }

    @Override
    public void saveOrUpdate(Long userId, SysDesignWorkspaceBo bo) {
    }
}
