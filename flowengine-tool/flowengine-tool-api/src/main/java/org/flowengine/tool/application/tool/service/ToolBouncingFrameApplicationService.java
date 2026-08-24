package org.flowengine.tool.application.tool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.tool.domain.model.tool.entity.ToolBouncingFrame;
import org.flowengine.tool.infrastructure.tool.mapper.ToolBouncingFrameMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-弹窗应用服务
 * 迁移自 jeespring-framework/bouncingFrame/
 */
@Service
@RequiredArgsConstructor
public class ToolBouncingFrameApplicationService {

    private final ToolBouncingFrameMapper bouncingFrameMapper;

    public List<ToolBouncingFrame> list(String status) {
        LambdaQueryWrapper<ToolBouncingFrame> w = Wrappers.lambdaQuery();
        if (status != null && !status.isBlank()) {
            w.eq(ToolBouncingFrame::getStatus, status);
        }
        w.orderByAsc(ToolBouncingFrame::getSort);
        return bouncingFrameMapper.selectList(w);
    }

    public List<ToolBouncingFrame> listActive() {
        LocalDateTime now = LocalDateTime.now();
        return bouncingFrameMapper.selectList(
                Wrappers.<ToolBouncingFrame>lambdaQuery()
                        .eq(ToolBouncingFrame::getStatus, "1")
                        .and(w -> w
                                .isNull(ToolBouncingFrame::getStartTime)
                                .or()
                                .le(ToolBouncingFrame::getStartTime, now)
                        )
                        .and(w -> w
                                .isNull(ToolBouncingFrame::getEndTime)
                                .or()
                                .ge(ToolBouncingFrame::getEndTime, now)
                        )
                        .orderByAsc(ToolBouncingFrame::getSort)
        );
    }

    public ToolBouncingFrame getById(String id) {
        return bouncingFrameMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public ToolBouncingFrame save(ToolBouncingFrame frame, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (frame.getId() == null || frame.getId().isBlank()) {
            frame.setCreateBy(userId);
            frame.setCreateTime(now);
            frame.setUpdateBy(userId);
            frame.setUpdateTime(now);
            if (frame.getDelFlag() == null) {
                frame.setDelFlag("0");
            }
            bouncingFrameMapper.insert(frame);
        } else {
            frame.setUpdateBy(userId);
            frame.setUpdateTime(now);
            bouncingFrameMapper.updateById(frame);
        }
        return frame;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return bouncingFrameMapper.deleteById(id) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(String id, String status) {
        ToolBouncingFrame frame = new ToolBouncingFrame();
        frame.setId(id);
        frame.setStatus(status);
        return bouncingFrameMapper.updateById(frame) > 0;
    }
}
