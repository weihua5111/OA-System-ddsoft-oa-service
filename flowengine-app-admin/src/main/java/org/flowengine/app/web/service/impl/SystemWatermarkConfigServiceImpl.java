package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemWatermarkConfigBo;
import org.flowengine.app.web.domain.entity.SystemWatermarkConfig;
import org.flowengine.app.web.domain.vo.SystemWatermarkConfigVo;
import org.flowengine.app.web.mapper.SystemWatermarkConfigMapper;
import org.flowengine.app.web.service.ISystemWatermarkConfigService;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 水印配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemWatermarkConfigServiceImpl extends ServiceImpl<SystemWatermarkConfigMapper, SystemWatermarkConfig>
    implements ISystemWatermarkConfigService {

    @Override
    public Long create(SystemWatermarkConfigBo bo) {
        SystemWatermarkConfig entity = convertToEntity(bo);
        entity.setCreateUser(LoginHelper.getUserId());
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemWatermarkConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemWatermarkConfig entity = convertToEntity(bo);
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemWatermarkConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemWatermarkConfigVo> queryPage(SystemWatermarkConfigBo bo) {
        LambdaQueryWrapper<SystemWatermarkConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemWatermarkConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemWatermarkConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemWatermarkConfigVo getMatched(String userId, String deptId, String roleId) {
        LambdaQueryWrapper<SystemWatermarkConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemWatermarkConfig::getEnabled, 1);
        // 作用域条件按实传参数动态拼接：原实现三个 or() 为无条件调用，
        // 任一参数缺省时拼出「AND (like ? OR )」悬空语法，SQL 直接报错
        if (StringUtils.hasText(userId) || StringUtils.hasText(deptId) || StringUtils.hasText(roleId)) {
            wrapper.and(w -> {
                boolean first = true;
                if (StringUtils.hasText(userId)) {
                    w.nested(x -> x.like(SystemWatermarkConfig::getEffectiveUser, userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemWatermarkConfig::getEffectiveDepartment, deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemWatermarkConfig::getEffectiveRole, roleId));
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
    public boolean saveOrUpdateForCurrentUser(SystemWatermarkConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemWatermarkConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemWatermarkConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemWatermarkConfig::getEnabled, 1);
        SystemWatermarkConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemWatermarkConfig entity = new SystemWatermarkConfig();
            copyBoToEntity(bo, entity);
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEnabled(1);
            entity.setIsDefault(bo.getIsDefault() != null ? bo.getIsDefault() : 0);
            entity.setCreateUser(userId);
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemWatermarkConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemWatermarkConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemWatermarkConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemWatermarkConfig::getEnabled, 1);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    private SystemWatermarkConfig convertToEntity(SystemWatermarkConfigBo bo) {
        SystemWatermarkConfig entity = new SystemWatermarkConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        entity.setContent(bo.getContent() != null ? JsonUtils.toJsonString(bo.getContent()) : null);
        entity.setFontColor(bo.getFontColor());
        entity.setFontSize(bo.getFontSize());
        entity.setFontWeight(bo.getFontWeight());
        entity.setFontFamily(bo.getFontFamily());
        entity.setZIndex(bo.getZIndex());
        entity.setRotate(bo.getRotate());
        entity.setGapX(bo.getGapX());
        entity.setGapY(bo.getGapY());
        entity.setOffsetX(bo.getOffsetX());
        entity.setOffsetY(bo.getOffsetY());
        entity.setWidth(bo.getWidth());
        entity.setHeight(bo.getHeight());
        return entity;
    }

    private void copyBoToEntity(SystemWatermarkConfigBo bo, SystemWatermarkConfig entity) {
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        entity.setContent(bo.getContent() != null ? JsonUtils.toJsonString(bo.getContent()) : null);
        entity.setFontColor(bo.getFontColor());
        entity.setFontSize(bo.getFontSize());
        entity.setFontWeight(bo.getFontWeight());
        entity.setFontFamily(bo.getFontFamily());
        entity.setZIndex(bo.getZIndex());
        entity.setRotate(bo.getRotate());
        entity.setGapX(bo.getGapX());
        entity.setGapY(bo.getGapY());
        entity.setOffsetX(bo.getOffsetX());
        entity.setOffsetY(bo.getOffsetY());
        entity.setWidth(bo.getWidth());
        entity.setHeight(bo.getHeight());
    }

    private SystemWatermarkConfigVo convertToVo(SystemWatermarkConfig entity) {
        if (entity == null) return null;
        SystemWatermarkConfigVo vo = new SystemWatermarkConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setConfigKey(entity.getConfigKey());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setIsDefault(entity.getIsDefault());
        vo.setContent(entity.getContent());
        vo.setFontColor(entity.getFontColor());
        vo.setFontSize(entity.getFontSize());
        vo.setFontWeight(entity.getFontWeight());
        vo.setFontFamily(entity.getFontFamily());
        vo.setZIndex(entity.getZIndex());
        vo.setRotate(entity.getRotate());
        vo.setGapX(entity.getGapX());
        vo.setGapY(entity.getGapY());
        vo.setOffsetX(entity.getOffsetX());
        vo.setOffsetY(entity.getOffsetY());
        vo.setWidth(entity.getWidth());
        vo.setHeight(entity.getHeight());
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private List<SystemWatermarkConfigVo> convertToVoList(List<SystemWatermarkConfig> list) {
        List<SystemWatermarkConfigVo> voList = new ArrayList<>();
        for (SystemWatermarkConfig e : list) {
            voList.add(convertToVo(e));
        }
        return voList;
    }
}
