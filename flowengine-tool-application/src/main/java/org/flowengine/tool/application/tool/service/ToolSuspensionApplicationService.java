package org.flowengine.tool.application.tool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.tool.domain.model.tool.entity.ToolSuspension;
import org.flowengine.tool.infrastructure.tool.mapper.ToolSuspensionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-悬浮框应用服务
 * 迁移自 jeespring-framework/suspension/
 */
@Service
@RequiredArgsConstructor
public class ToolSuspensionApplicationService {

    private final ToolSuspensionMapper suspensionMapper;

    public List<ToolSuspension> list(String type, String status) {
        LambdaQueryWrapper<ToolSuspension> w = Wrappers.lambdaQuery();
        if (type != null && !type.isBlank()) {
            w.eq(ToolSuspension::getType, type);
        }
        if (status != null && !status.isBlank()) {
            w.eq(ToolSuspension::getStatus, status);
        }
        w.orderByAsc(ToolSuspension::getSort);
        return suspensionMapper.selectList(w);
    }

    public List<ToolSuspension> listActive(String type) {
        LambdaQueryWrapper<ToolSuspension> w = Wrappers.lambdaQuery();
        w.eq(ToolSuspension::getStatus, "1");
        if (type != null && !type.isBlank()) {
            w.eq(ToolSuspension::getType, type);
        }
        w.orderByAsc(ToolSuspension::getSort);
        return suspensionMapper.selectList(w);
    }

    public ToolSuspension getById(String id) {
        return suspensionMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public ToolSuspension save(ToolSuspension suspension, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (suspension.getId() == null || suspension.getId().isBlank()) {
            suspension.setCreateBy(userId);
            suspension.setCreateTime(now);
            suspension.setUpdateBy(userId);
            suspension.setUpdateTime(now);
            if (suspension.getDelFlag() == null) {
                suspension.setDelFlag("0");
            }
            suspensionMapper.insert(suspension);
        } else {
            suspension.setUpdateBy(userId);
            suspension.setUpdateTime(now);
            suspensionMapper.updateById(suspension);
        }
        return suspension;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return suspensionMapper.deleteById(id) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(String id, String status) {
        ToolSuspension suspension = new ToolSuspension();
        suspension.setId(id);
        suspension.setStatus(status);
        return suspensionMapper.updateById(suspension) > 0;
    }
}
