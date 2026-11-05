package org.flowengine.community.application.info.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.info.service.InfoSystemConfigService;
import org.flowengine.community.infrastructure.info.mapper.InfoSystemConfigMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoSystemConfigPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 信息系统配置 Service 实现
 *
 * @author flowengine
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class InfoSystemConfigServiceImpl implements InfoSystemConfigService {

    private final InfoSystemConfigMapper configMapper;

    @Override
    public Map<String, String> getAllConfig() {
        LambdaQueryWrapper<InfoSystemConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InfoSystemConfigPO::getDelFlag, "0");
        List<InfoSystemConfigPO> list = configMapper.selectList(wrapper);
        Map<String, String> result = new HashMap<>();
        for (InfoSystemConfigPO po : list) {
            result.put(po.getConfigKey(), po.getConfigValue());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveConfig(String configKey, String configValue, String remark) {
        // 先查询是否已存在
        LambdaQueryWrapper<InfoSystemConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InfoSystemConfigPO::getConfigKey, configKey);
        wrapper.eq(InfoSystemConfigPO::getDelFlag, "0");
        InfoSystemConfigPO existing = configMapper.selectOne(wrapper);

        if (existing != null) {
            // 更新
            existing.setConfigValue(configValue);
            if (remark != null) {
                existing.setRemark(remark);
            }
            configMapper.updateById(existing);
        } else {
            // 新增
            InfoSystemConfigPO po = new InfoSystemConfigPO();
            po.setConfigKey(configKey);
            po.setConfigValue(configValue);
            po.setRemark(remark);
            po.setDelFlag("0");
            configMapper.insert(po);
        }
    }
}
