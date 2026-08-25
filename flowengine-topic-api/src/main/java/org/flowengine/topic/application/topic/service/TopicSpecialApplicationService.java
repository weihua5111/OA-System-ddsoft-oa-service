package org.flowengine.topic.application.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.topic.domain.model.topic.entity.TopicSpecial;
import org.flowengine.topic.infrastructure.topic.mapper.TopicSpecialMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-信息专题应用服务
 * 迁移自 jeespring-framework/special/
 */
@Service
@RequiredArgsConstructor
public class TopicSpecialApplicationService {

    private final TopicSpecialMapper specialMapper;

    public List<TopicSpecial> list(String name, String type) {
        LambdaQueryWrapper<TopicSpecial> w = Wrappers.lambdaQuery();
        if (name != null && !name.isBlank()) {
            w.like(TopicSpecial::getName, name);
        }
        if (type != null && !type.isBlank()) {
            w.eq(TopicSpecial::getType, type);
        }
        w.orderByDesc(TopicSpecial::getCreateTime);
        return specialMapper.selectList(w);
    }

    public TopicSpecial getById(String id) {
        return specialMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public TopicSpecial save(TopicSpecial special, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (special.getId() == null || special.getId().isBlank()) {
            special.setCreateBy(userId);
            special.setCreateTime(now);
            special.setUpdateBy(userId);
            special.setUpdateTime(now);
            if (special.getDelFlag() == null) {
                special.setDelFlag("0");
            }
            specialMapper.insert(special);
        } else {
            special.setUpdateBy(userId);
            special.setUpdateTime(now);
            specialMapper.updateById(special);
        }
        return special;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return specialMapper.deleteById(id) > 0;
    }
}
