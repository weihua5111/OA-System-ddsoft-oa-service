package org.flowengine.tool.application.tool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.tool.domain.model.tool.entity.ToolFootprint;
import org.flowengine.tool.infrastructure.tool.mapper.ToolFootprintMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-浏览足迹应用服务
 * 迁移自 jeespring-framework/footprint/
 */
@Service
@RequiredArgsConstructor
public class ToolFootprintApplicationService {

    private final ToolFootprintMapper footprintMapper;

    public List<ToolFootprint> listByUser(String userId, int pageNo, int pageSize) {
        LambdaQueryWrapper<ToolFootprint> w = Wrappers.lambdaQuery();
        if (userId != null && !userId.isBlank()) {
            w.eq(ToolFootprint::getUserId, userId);
        }
        w.orderByDesc(ToolFootprint::getCreateTime);
        w.last("LIMIT " + pageSize + " OFFSET " + ((pageNo - 1) * pageSize));
        return footprintMapper.selectList(w);
    }

    public int countByUser(String userId) {
        LambdaQueryWrapper<ToolFootprint> w = Wrappers.lambdaQuery();
        if (userId != null && !userId.isBlank()) {
            w.eq(ToolFootprint::getUserId, userId);
        }
        return footprintMapper.selectCount(w).intValue();
    }

    @Transactional(rollbackFor = Exception.class)
    public ToolFootprint save(ToolFootprint footprint) {
        LocalDateTime now = LocalDateTime.now();
        if (footprint.getId() == null || footprint.getId().isBlank()) {
            footprint.setCreateTime(now);
            if (footprint.getDelFlag() == null) {
                footprint.setDelFlag("0");
            }
            footprintMapper.insert(footprint);
        } else {
            footprintMapper.updateById(footprint);
        }
        return footprint;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return footprintMapper.deleteById(id) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByUser(String userId) {
        LambdaQueryWrapper<ToolFootprint> w = Wrappers.lambdaQuery();
        if (userId != null && !userId.isBlank()) {
            w.eq(ToolFootprint::getUserId, userId);
        }
        return footprintMapper.delete(w) > 0;
    }
}
