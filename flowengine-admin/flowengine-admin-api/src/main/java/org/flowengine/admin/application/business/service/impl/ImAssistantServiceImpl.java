package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.ImAssistantService;
import org.flowengine.admin.domain.model.business.entity.ImAssistant;
import org.flowengine.admin.infrastructure.business.mapper.ImAssistantMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * IM 小助手服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImAssistantServiceImpl implements ImAssistantService {

    private final ImAssistantMapper mapper;

    @Override
    public List<ImAssistant> listAll() {
        LambdaQueryWrapper<ImAssistant> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(ImAssistant::getSort)
               .orderByDesc(ImAssistant::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public ImAssistant getById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(ImAssistant entity) {
        if (entity.getId() == null) {
            return mapper.insert(entity) > 0;
        }
        return mapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return mapper.deleteById(id) > 0;
    }
}