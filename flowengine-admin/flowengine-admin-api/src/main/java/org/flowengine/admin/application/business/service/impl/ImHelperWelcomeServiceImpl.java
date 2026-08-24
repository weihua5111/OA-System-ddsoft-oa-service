package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.ImHelperWelcomeService;
import org.flowengine.admin.domain.model.business.entity.ImHelperWelcome;
import org.flowengine.admin.infrastructure.business.mapper.ImHelperWelcomeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * IM 开场白服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImHelperWelcomeServiceImpl implements ImHelperWelcomeService {

    private final ImHelperWelcomeMapper mapper;

    @Override
    public List<ImHelperWelcome> list() {
        LambdaQueryWrapper<ImHelperWelcome> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(ImHelperWelcome::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public ImHelperWelcome getById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(ImHelperWelcome entity) {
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