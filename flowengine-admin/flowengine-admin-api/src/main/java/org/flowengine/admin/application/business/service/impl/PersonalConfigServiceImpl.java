package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.PersonalConfigService;
import org.flowengine.admin.domain.model.business.entity.PersonalConfigEntity;
import org.flowengine.admin.infrastructure.business.mapper.PersonalConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 个人设置-系统配置 KV 服务实现
 * 存在则更新、不存在则插入；返回真实写库结果，杜绝"假成功"
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PersonalConfigServiceImpl implements PersonalConfigService {

    private final PersonalConfigMapper personalConfigMapper;

    @Override
    public String getValue(String configKey) {
        PersonalConfigEntity entity = selectByKey(configKey);
        return entity == null ? null : entity.getConfigValue();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveValue(String configKey, String configValue, String description) {
        PersonalConfigEntity entity = selectByKey(configKey);
        boolean success;
        if (entity != null) {
            entity.setConfigValue(configValue);
            if (description != null) {
                entity.setDescription(description);
            }
            success = personalConfigMapper.updateById(entity) > 0;
        } else {
            PersonalConfigEntity newEntity = new PersonalConfigEntity()
                    .setConfigKey(configKey)
                    .setConfigValue(configValue)
                    .setDescription(description)
                    .setDelFlag("0");
            success = personalConfigMapper.insert(newEntity) > 0;
        }
        if (!success) {
            log.error("个人配置保存失败(假成功风险)：configKey={}", configKey);
        }
        return success;
    }

    private PersonalConfigEntity selectByKey(String configKey) {
        LambdaQueryWrapper<PersonalConfigEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PersonalConfigEntity::getConfigKey, configKey);
        wrapper.last("LIMIT 1");
        return personalConfigMapper.selectOne(wrapper);
    }
}