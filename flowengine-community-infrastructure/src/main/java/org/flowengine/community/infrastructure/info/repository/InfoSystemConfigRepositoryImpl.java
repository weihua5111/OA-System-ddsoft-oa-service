package org.flowengine.community.infrastructure.info.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.info.InfoSystemConfigRepository;
import org.flowengine.community.infrastructure.info.mapper.InfoSystemConfigMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoSystemConfigPO;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 信息系统配置仓储实现。
 *
 * <p>从 application 层迁入的 Mapper/PO 访问逻辑，行为与原
 * {@code InfoSystemConfigServiceImpl} 保持一致。</p>
 */
@Repository
@RequiredArgsConstructor
public class InfoSystemConfigRepositoryImpl implements InfoSystemConfigRepository {

    private final InfoSystemConfigMapper configMapper;

    @Override
    public Map<String, String> findAllConfig() {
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
    public void save(String configKey, String configValue, String remark) {
        LambdaQueryWrapper<InfoSystemConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InfoSystemConfigPO::getConfigKey, configKey);
        wrapper.eq(InfoSystemConfigPO::getDelFlag, "0");
        InfoSystemConfigPO existing = configMapper.selectOne(wrapper);

        if (existing != null) {
            existing.setConfigValue(configValue);
            if (remark != null) {
                existing.setRemark(remark);
            }
            configMapper.updateById(existing);
        } else {
            InfoSystemConfigPO po = new InfoSystemConfigPO();
            po.setConfigKey(configKey);
            po.setConfigValue(configValue);
            po.setRemark(remark);
            po.setDelFlag("0");
            configMapper.insert(po);
        }
    }
}
