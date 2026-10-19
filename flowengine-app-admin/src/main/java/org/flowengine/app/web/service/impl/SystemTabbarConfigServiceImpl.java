package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemTabbarConfigBo;
import org.flowengine.app.web.domain.entity.SystemTabbarConfig;
import org.flowengine.app.web.domain.vo.SystemTabbarConfigVo;
import org.flowengine.app.web.mapper.SystemTabbarConfigMapper;
import org.flowengine.app.web.service.ISystemTabbarConfigService;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 标签栏配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemTabbarConfigServiceImpl extends ServiceImpl<SystemTabbarConfigMapper, SystemTabbarConfig>
    implements ISystemTabbarConfigService {

    @Override
    public Long create(SystemTabbarConfigBo bo) {
        SystemTabbarConfig entity = convertToEntity(bo);
        entity.setCreateUser(LoginHelper.getUserId());
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemTabbarConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemTabbarConfig entity = convertToEntity(bo);
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemTabbarConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemTabbarConfigVo> queryPage(SystemTabbarConfigBo bo) {
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemTabbarConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemTabbarConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemTabbarConfigVo getMatched(String userId, String deptId, String roleId) {
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemTabbarConfig::getEnabled, 1);
        // 作用域条件按实传参数动态拼接：原实现三个 or() 为无条件调用，
        // 任一参数缺省时拼出「AND (like ? OR )」悬空语法，SQL 直接报错
        if (StringUtils.hasText(userId) || StringUtils.hasText(deptId) || StringUtils.hasText(roleId)) {
            wrapper.and(w -> {
                boolean first = true;
                if (StringUtils.hasText(userId)) {
                    w.nested(x -> x.like(SystemTabbarConfig::getEffectiveUser, userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemTabbarConfig::getEffectiveDepartment, deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemTabbarConfig::getEffectiveRole, roleId));
                }
            });
        } else {
            // 三参数全空：原实现会拼出空括号非法 SQL。语义上无任何作用域可匹配，
            // 与前端约定一致返回 null（02 文档：接口失败返回 data=null 走前端兜底）
            return null;
        }
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    @Override
    public boolean saveOrUpdateForCurrentUser(SystemTabbarConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemTabbarConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemTabbarConfig::getEnabled, 1);
        SystemTabbarConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemTabbarConfig entity = new SystemTabbarConfig();
            copyBoToEntity(bo, entity);
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEnabled(1);
            entity.setCreateUser(userId);
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemTabbarConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemTabbarConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemTabbarConfig::getEnabled, 1);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    private SystemTabbarConfig convertToEntity(SystemTabbarConfigBo bo) {
        SystemTabbarConfig entity = new SystemTabbarConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        entity.setCustomButton(bo.getCustomButton());
        entity.setButtonHeight(bo.getButtonHeight());
        entity.setTabBarButtons(bo.getTabBarButtons() != null ? JsonUtils.toJsonString(bo.getTabBarButtons()) : null);
        entity.setCustomButtons(bo.getCustomButtons() != null ? JsonUtils.toJsonString(bo.getCustomButtons()) : null);
        return entity;
    }

    private void copyBoToEntity(SystemTabbarConfigBo bo, SystemTabbarConfig entity) {
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        entity.setCustomButton(bo.getCustomButton());
        entity.setButtonHeight(bo.getButtonHeight());
        entity.setTabBarButtons(bo.getTabBarButtons() != null ? JsonUtils.toJsonString(bo.getTabBarButtons()) : null);
        entity.setCustomButtons(bo.getCustomButtons() != null ? JsonUtils.toJsonString(bo.getCustomButtons()) : null);
    }

    private SystemTabbarConfigVo convertToVo(SystemTabbarConfig entity) {
        if (entity == null) return null;
        SystemTabbarConfigVo vo = new SystemTabbarConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setConfigKey(entity.getConfigKey());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setIsDefault(entity.getIsDefault());
        vo.setCustomButton(entity.getCustomButton());
        vo.setButtonHeight(entity.getButtonHeight());
        parseJsonField(vo, entity, "getTabBarButtons", "setTabBarButtons");
        parseJsonField(vo, entity, "getCustomButtons", "setCustomButtons");
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private void parseJsonField(SystemTabbarConfigVo vo, SystemTabbarConfig entity, String getter, String setter) {
        try {
            var method = SystemTabbarConfig.class.getMethod(getter);
            String json = (String) method.invoke(entity);
            if (StringUtils.hasText(json)) {
                var voMethod = SystemTabbarConfigVo.class.getMethod(setter, Object.class);
                voMethod.invoke(vo, JsonUtils.parseObject(json, Object.class));
            }
        } catch (Exception e) {
            log.trace("parseJsonField failed", e);
        }
    }

    private List<SystemTabbarConfigVo> convertToVoList(List<SystemTabbarConfig> list) {
        List<SystemTabbarConfigVo> voList = new ArrayList<>();
        for (SystemTabbarConfig e : list) {
            voList.add(convertToVo(e));
        }
        return voList;
    }
}
