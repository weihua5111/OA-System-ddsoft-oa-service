package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AddressSettingService;
import org.flowengine.admin.domain.model.business.entity.AddressSetting;
import org.flowengine.admin.infrastructure.business.mapper.AddressSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 通讯录整体配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AddressSettingServiceImpl implements AddressSettingService {

    private final AddressSettingMapper mapper;

    @Override
    public List<AddressSetting> listAll() {
        return mapper.selectAll();
    }

    @Override
    public AddressSetting getByConfigKey(String configKey) {
        return mapper.selectByConfigKey(configKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(AddressSetting entity) {
        if (entity.getId() == null) {
            return mapper.insert(entity) > 0;
        }
        return mapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveAll(List<AddressSetting> list) {
        if (list == null || list.isEmpty()) {
            return true;
        }
        for (AddressSetting item : list) {
            AddressSetting exist = mapper.selectByConfigKey(item.getConfigKey());
            if (exist == null) {
                mapper.insert(item);
            } else {
                item.setId(exist.getId());
                mapper.updateById(item);
            }
        }
        return true;
    }
}