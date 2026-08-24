package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.PaymentConfigService;
import org.flowengine.admin.domain.model.business.entity.PaymentConfigEntity;
import org.flowengine.admin.infrastructure.business.mapper.PaymentConfigMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 支付配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentConfigServiceImpl implements PaymentConfigService {

    private final PaymentConfigMapper paymentConfigMapper;

    @Override
    public List<PaymentConfigEntity> list() {
        LambdaQueryWrapper<PaymentConfigEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(PaymentConfigEntity::getCreateTime);
        return paymentConfigMapper.selectList(wrapper);
    }

    @Override
    public PaymentConfigEntity getById(Long id) {
        return paymentConfigMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "paymentConfig", allEntries = true)
    public boolean save(PaymentConfigEntity entity) {
        if (entity.getId() != null) {
            return paymentConfigMapper.updateById(entity) > 0;
        } else {
            return paymentConfigMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "paymentConfig", allEntries = true)
    public boolean deleteById(Long id) {
        return paymentConfigMapper.deleteById(id) > 0;
    }
}
