package org.flowengine.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysDesignWorkspace;
import org.flowengine.system.domain.bo.SysDesignWorkspaceBo;
import org.flowengine.system.domain.vo.SysDesignWorkspaceVo;
import org.flowengine.system.mapper.SysDesignWorkspaceMapper;
import org.flowengine.system.service.ISysDesignWorkspaceService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 设计工作空间服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysDesignWorkspaceServiceImpl implements ISysDesignWorkspaceService {

    private final SysDesignWorkspaceMapper workspaceMapper;

    @Override
    public R<SysDesignWorkspaceVo> save(SysDesignWorkspaceBo bo) {
        SysDesignWorkspace workspace = BeanUtil.copyProperties(bo, SysDesignWorkspace.class);
        if (ObjectUtil.isNotNull(bo.getId())) {
            workspaceMapper.updateById(workspace);
        } else {
            workspace.setUserId(LoginHelper.getUserId());
            workspaceMapper.insert(workspace);
        }
        return R.ok(BeanUtil.copyProperties(workspace, SysDesignWorkspaceVo.class));
    }

    @Override
    public R<SysDesignWorkspaceVo> getById(String id) {
        SysDesignWorkspace workspace = workspaceMapper.selectById(id);
        if (ObjectUtil.isNull(workspace)) {
            throw new ServiceException("工作空间不存在");
        }
        return R.ok(BeanUtil.copyProperties(workspace, SysDesignWorkspaceVo.class));
    }

    @Override
    public R<Void> deleteById(String id) {
        workspaceMapper.deleteById(id);
        return R.ok();
    }

    @Override
    public R<List<SysDesignWorkspaceVo>> getMyWorkspaces() {
        LambdaQueryWrapper<SysDesignWorkspace> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignWorkspace::getUserId, LoginHelper.getUserId())
            .orderByDesc(SysDesignWorkspace::getCreateTime);
        List<SysDesignWorkspace> workspaces = workspaceMapper.selectList(wrapper);
        return R.ok(BeanUtil.copyToList(workspaces, SysDesignWorkspaceVo.class));
    }

    @Override
    public R<List<SysDesignWorkspaceVo>> getByUserId(Long userId) {
        // 20261001-audit: 强制当前用户 —— 忽略入参 userId，只返回当前登录用户自己的工作空间，
        // 防止任意登录用户传他人 ID 越权读取他人工作空间；语义与 getMyWorkspaces 一致。
        Long currentUserId = LoginHelper.getUserId();
        if (currentUserId == null) {
            return R.fail("未登录或会话已过期");
        }
        LambdaQueryWrapper<SysDesignWorkspace> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignWorkspace::getUserId, currentUserId)
            .orderByDesc(SysDesignWorkspace::getCreateTime);
        List<SysDesignWorkspace> workspaces = workspaceMapper.selectList(wrapper);
        return R.ok(BeanUtil.copyToList(workspaces, SysDesignWorkspaceVo.class));
    }

    @Override
    public R<SysDesignWorkspaceVo> getOrCreate(Long userId) {
        if (userId == null) {
            return R.fail("登录用户ID为空");
        }
        LambdaQueryWrapper<SysDesignWorkspace> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignWorkspace::getUserId, userId)
            .orderByDesc(SysDesignWorkspace::getCreateTime)
            .last("LIMIT 1");
        SysDesignWorkspace workspace = workspaceMapper.selectOne(wrapper);
        if (ObjectUtil.isNull(workspace)) {
            SysDesignWorkspace newWorkspace = new SysDesignWorkspace();
            newWorkspace.setUserId(userId);
            newWorkspace.setName("默认工作空间");
            workspaceMapper.insert(newWorkspace);
            workspace = newWorkspace;
        }
        return R.ok(BeanUtil.copyProperties(workspace, SysDesignWorkspaceVo.class));
    }

    @Override
    public R<SysDesignWorkspaceVo> saveOrUpdate(Long userId, SysDesignWorkspaceBo bo) {
        if (userId == null) {
            return R.fail("登录用户ID为空");
        }
        LambdaQueryWrapper<SysDesignWorkspace> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignWorkspace::getUserId, userId)
            .orderByDesc(SysDesignWorkspace::getCreateTime)
            .last("LIMIT 1");
        SysDesignWorkspace workspace = workspaceMapper.selectOne(wrapper);
        log.info("[saveOrUpdate] 调试: userId={}, selectOne找到={}",
            userId, workspace == null ? "否" : workspace.getId());
        if (ObjectUtil.isNull(workspace)) {
            // 20260810-陈伟华-修复：原代码用 BeanUtil.copyProperties(bo, SysDesignWorkspace.class) + setUserId，
            //          但 INSERT SQL 不包含 user_id 列（PG NOT NULL 违反）。
            //          改用 new + setUserId + 单独 copy 字段，避免任何 copy 时覆盖 userId 的风险。
            workspace = new SysDesignWorkspace();
            workspace.setUserId(userId);
            log.info("[saveOrUpdate] INSERT 路径: workspace.userId={}", workspace.getUserId());
            if (bo != null) {
                workspace.setGlobalSettings(bo.getGlobalSettings());
                workspace.setUserPreferences(bo.getUserPreferences());
                workspace.setSettings(bo.getSettings());
                workspace.setExtraJson(bo.getExtraJson());
                workspace.setName(bo.getName());
                workspace.setDescription(bo.getDescription());
            }
            log.info("[saveOrUpdate] INSERT 路径 (复制后): workspace.userId={}", workspace.getUserId());
            workspaceMapper.insert(workspace);
        } else {
            // 20260914-chenweihua-禁止 copyProperties：bo.id 为 null 会冲掉主键，updateById 条件失效、settings 写不进库
            if (bo != null) {
                if (bo.getGlobalSettings() != null) {
                    workspace.setGlobalSettings(bo.getGlobalSettings());
                }
                if (bo.getUserPreferences() != null) {
                    workspace.setUserPreferences(bo.getUserPreferences());
                }
                if (bo.getSettings() != null) {
                    workspace.setSettings(bo.getSettings());
                }
                if (bo.getExtraJson() != null) {
                    workspace.setExtraJson(bo.getExtraJson());
                }
                if (bo.getName() != null && !bo.getName().isBlank()) {
                    workspace.setName(bo.getName());
                }
                if (bo.getDescription() != null) {
                    workspace.setDescription(bo.getDescription());
                }
            }
            workspace.setUserId(userId);
            workspaceMapper.updateById(workspace);
        }
        return R.ok(BeanUtil.copyProperties(workspace, SysDesignWorkspaceVo.class));
    }
}