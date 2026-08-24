package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.OrderSettingService;
import org.flowengine.admin.domain.model.business.entity.OrderSettingEntity;
import org.flowengine.admin.infrastructure.business.mapper.OrderSettingMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 订单设置服务实现
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderSettingServiceImpl implements OrderSettingService {

    private final OrderSettingMapper orderSettingMapper;

    /**
     * 延迟注入自身代理，解决同类方法调用不走AOP代理问题
     */
    @Lazy
    @Resource
    private OrderSettingService self;

    @Override
    public List<OrderSettingEntity> list() {
        LambdaQueryWrapper<OrderSettingEntity> wrapper = new LambdaQueryWrapper<>();
        return orderSettingMapper.selectList(wrapper);
    }

    @Override
    public List<OrderSettingEntity> listEnabled() {
        LambdaQueryWrapper<OrderSettingEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OrderSettingEntity::getDelFlag, 0);
        return orderSettingMapper.selectList(wrapper);
    }

    @Override
    public OrderSettingEntity getById(Long id) {
        return orderSettingMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "orderSetting", allEntries = true)
    public boolean deleteById(Long id) {
        return orderSettingMapper.deleteById(id) > 0;
    }

    @Override
    @Cacheable(value = "orderSetting", key = "'default'")
    public OrderSettingEntity get() {
        return get(null);
    }

    @Override
    @Cacheable(value = "orderSetting", key = "#tenantId")
    public OrderSettingEntity get(Long tenantId) {
        LambdaQueryWrapper<OrderSettingEntity> wrapper = new LambdaQueryWrapper<>();
        if (tenantId != null) {
            wrapper.eq(OrderSettingEntity::getTenantId, tenantId);
        }
        wrapper.last("LIMIT 1");
        return orderSettingMapper.selectOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "orderSetting", allEntries = true)
    public boolean save(OrderSettingEntity entity) {
        // 使用自身代理调用，确保事务生效
        OrderSettingEntity existing = self.get(entity.getTenantId());

        if (existing != null) {
            entity.setId(existing.getId());
            return orderSettingMapper.updateById(entity) > 0;
        } else {
            return orderSettingMapper.insert(entity) > 0;
        }
    }
}
