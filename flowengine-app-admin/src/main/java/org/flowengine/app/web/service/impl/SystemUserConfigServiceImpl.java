package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.entity.SystemUserConfig;
import org.flowengine.app.web.domain.vo.SystemUserConfigVo;
import org.flowengine.app.web.mapper.SystemUserConfigMapper;
import org.flowengine.app.web.service.ISystemUserConfigService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

/**
 * 用户配置服务实现
 *
 * @author flowengine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemUserConfigServiceImpl extends ServiceImpl<SystemUserConfigMapper, SystemUserConfig>
    implements ISystemUserConfigService {

    @Override
    public SystemUserConfigVo get(String configType) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemUserConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemUserConfig::getUserId, userId);
        wrapper.eq(SystemUserConfig::getConfigType, configType);
        wrapper.last("LIMIT 1");
        SystemUserConfig entity = baseMapper.selectOne(wrapper);
        return convertToVo(entity);
    }

    @Override
    public void save(String configType, String configContent) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemUserConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemUserConfig::getUserId, userId);
        wrapper.eq(SystemUserConfig::getConfigType, configType);
        wrapper.last("LIMIT 1");
        SystemUserConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            existing.setConfigContent(configContent);
            baseMapper.updateById(existing);
        } else {
            SystemUserConfig entity = new SystemUserConfig();
            entity.setUserId(userId);
            entity.setConfigType(configType);
            entity.setConfigContent(configContent);
            baseMapper.insert(entity);
        }
    }

    private SystemUserConfigVo convertToVo(SystemUserConfig entity) {
        if (entity == null) return null;
        SystemUserConfigVo vo = new SystemUserConfigVo();
        vo.setId(entity.getId());
        vo.setUserId(entity.getUserId());
        vo.setConfigType(entity.getConfigType());
        vo.setConfigContent(entity.getConfigContent());
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }
}