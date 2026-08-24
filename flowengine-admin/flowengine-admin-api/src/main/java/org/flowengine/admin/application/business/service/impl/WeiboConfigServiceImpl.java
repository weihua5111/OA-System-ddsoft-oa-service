package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.WeiboConfigService;
import org.flowengine.admin.domain.model.business.entity.WeiboConfigEntity;
import org.flowengine.admin.infrastructure.business.mapper.WeiboConfigMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 微博配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WeiboConfigServiceImpl implements WeiboConfigService {

    private final WeiboConfigMapper weiboConfigMapper;

    @Override
    public List<WeiboConfigEntity> list() {
        LambdaQueryWrapper<WeiboConfigEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(WeiboConfigEntity::getCreateTime);
        return weiboConfigMapper.selectList(wrapper);
    }

    @Override
    public WeiboConfigEntity getById(Long id) {
        return weiboConfigMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "weiboConfig", allEntries = true)
    public boolean save(WeiboConfigEntity entity) {
        if (entity.getId() != null) {
            return weiboConfigMapper.updateById(entity) > 0;
        } else {
            return weiboConfigMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "weiboConfig", allEntries = true)
    public boolean deleteById(Long id) {
        return weiboConfigMapper.deleteById(id) > 0;
    }
}
