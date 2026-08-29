package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemAccessMonitoringConfigBo;
import org.flowengine.app.web.domain.entity.SystemAccessMonitoringConfig;
import org.flowengine.app.web.domain.vo.SystemAccessMonitoringConfigVo;
import org.flowengine.app.web.mapper.SystemAccessMonitoringConfigMapper;
import org.flowengine.app.web.service.ISystemAccessMonitoringConfigService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 访问监控配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemAccessMonitoringConfigServiceImpl extends ServiceImpl<SystemAccessMonitoringConfigMapper, SystemAccessMonitoringConfig>
    implements ISystemAccessMonitoringConfigService {

    @Override
    public Long create(SystemAccessMonitoringConfigBo bo) {
        SystemAccessMonitoringConfig entity = convertToEntity(bo);
        entity.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
        entity.setCreateUser(String.valueOf(LoginHelper.getUserId()));
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemAccessMonitoringConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemAccessMonitoringConfig entity = convertToEntity(bo);
        entity.setUpdateUser(String.valueOf(LoginHelper.getUserId()));
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemAccessMonitoringConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemAccessMonitoringConfigVo> queryPage(SystemAccessMonitoringConfigBo bo) {
        LambdaQueryWrapper<SystemAccessMonitoringConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemAccessMonitoringConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemAccessMonitoringConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemAccessMonitoringConfigVo getMatched(String userId, String deptId, String roleId) {
        LambdaQueryWrapper<SystemAccessMonitoringConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemAccessMonitoringConfig::getEnabled, 1);
        wrapper.and(w -> w
            .like(StringUtils.hasText(userId), SystemAccessMonitoringConfig::getEffectiveUser, userId)
            .or()
            .like(StringUtils.hasText(deptId), SystemAccessMonitoringConfig::getEffectiveDepartment, deptId)
            .or()
            .like(StringUtils.hasText(roleId), SystemAccessMonitoringConfig::getEffectiveRole, roleId)
        );
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    @Override
    public boolean saveOrUpdateForCurrentUser(SystemAccessMonitoringConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemAccessMonitoringConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemAccessMonitoringConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemAccessMonitoringConfig::getEnabled, 1);
        SystemAccessMonitoringConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            existing.setUpdateUser(String.valueOf(userId));
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemAccessMonitoringConfig entity = new SystemAccessMonitoringConfig();
            copyBoToEntity(bo, entity);
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEnabled(1);
            entity.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
            entity.setCreateUser(String.valueOf(userId));
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemAccessMonitoringConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemAccessMonitoringConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemAccessMonitoringConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemAccessMonitoringConfig::getEnabled, 1);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    private SystemAccessMonitoringConfig convertToEntity(SystemAccessMonitoringConfigBo bo) {
        SystemAccessMonitoringConfig entity = new SystemAccessMonitoringConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setMonitoringKeywords(bo.getMonitoringKeywords());
        entity.setContentFiltering(bo.getContentFiltering());
        entity.setContentMonitoring(bo.getContentMonitoring());
        entity.setSmartInterception(bo.getSmartInterception());
        entity.setContentAnalysis(bo.getContentAnalysis());
        return entity;
    }

    private void copyBoToEntity(SystemAccessMonitoringConfigBo bo, SystemAccessMonitoringConfig entity) {
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setMonitoringKeywords(bo.getMonitoringKeywords());
        entity.setContentFiltering(bo.getContentFiltering());
        entity.setContentMonitoring(bo.getContentMonitoring());
        entity.setSmartInterception(bo.getSmartInterception());
        entity.setContentAnalysis(bo.getContentAnalysis());
    }

    private SystemAccessMonitoringConfigVo convertToVo(SystemAccessMonitoringConfig entity) {
        if (entity == null) return null;
        SystemAccessMonitoringConfigVo vo = new SystemAccessMonitoringConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setMonitoringKeywords(entity.getMonitoringKeywords());
        vo.setContentFiltering(entity.getContentFiltering());
        vo.setContentMonitoring(entity.getContentMonitoring());
        vo.setSmartInterception(entity.getSmartInterception());
        vo.setContentAnalysis(entity.getContentAnalysis());
        vo.setTenantId(entity.getTenantId());
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private List<SystemAccessMonitoringConfigVo> convertToVoList(List<SystemAccessMonitoringConfig> list) {
        List<SystemAccessMonitoringConfigVo> voList = new ArrayList<>();
        for (SystemAccessMonitoringConfig entity : list) {
            voList.add(convertToVo(entity));
        }
        return voList;
    }
}
