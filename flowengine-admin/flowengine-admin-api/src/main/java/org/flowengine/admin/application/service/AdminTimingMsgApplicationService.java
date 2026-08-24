package org.flowengine.admin.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.entity.AdminTimingMsg;
import org.flowengine.admin.infrastructure.mapper.AdminTimingMsgMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminTimingMsgApplicationService {

    private final AdminTimingMsgMapper timingMsgMapper;

    public List<AdminTimingMsg> list(String userId, Integer sendFlag) {
        LambdaQueryWrapper<AdminTimingMsg> w = Wrappers.lambdaQuery();
        if (userId != null && !userId.isBlank()) {
            w.eq(AdminTimingMsg::getUserId, userId);
        }
        if (sendFlag != null) {
            w.eq(AdminTimingMsg::getSendFlag, sendFlag);
        }
        w.orderByDesc(AdminTimingMsg::getCreateTime);
        return timingMsgMapper.selectList(w);
    }

    public AdminTimingMsg getById(String id) {
        return timingMsgMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminTimingMsg save(AdminTimingMsg msg, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (msg.getId() == null || msg.getId().isBlank()) {
            msg.setCreateBy(userId);
            msg.setCreateTime(now);
            if (msg.getDelFlag() == null) {
                msg.setDelFlag("0");
            }
            timingMsgMapper.insert(msg);
        } else {
            timingMsgMapper.updateById(msg);
        }
        return msg;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return timingMsgMapper.deleteById(id) > 0;
    }
}
