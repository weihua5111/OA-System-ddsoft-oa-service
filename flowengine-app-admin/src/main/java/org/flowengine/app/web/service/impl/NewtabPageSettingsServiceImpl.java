package org.flowengine.app.web.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabPageSettingsBo;
import org.flowengine.app.web.domain.entity.NewtabPageSettings;
import org.flowengine.app.web.domain.vo.NewtabPageSettingsVo;
import org.flowengine.app.web.mapper.NewtabPageSettingsMapper;
import org.flowengine.app.web.service.INewtabPageSettingsService;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * 页面设置配置Service实现
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class NewtabPageSettingsServiceImpl extends ServiceImpl<NewtabPageSettingsMapper, NewtabPageSettings>
        implements INewtabPageSettingsService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(NewtabPageSettingsBo bo) {
        NewtabPageSettings entity = new NewtabPageSettings();
        convertBoToEntity(bo, entity);
        if (entity.getEnabled() == null) entity.setEnabled(1);
        if (entity.getIsDefault() == null) entity.setIsDefault(0);
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(NewtabPageSettingsBo bo) {
        if (bo.getId() == null) return false;
        NewtabPageSettings entity = new NewtabPageSettings();
        entity.setId(bo.getId());
        convertBoToEntity(bo, entity);

        LambdaUpdateWrapper<NewtabPageSettings> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(!StringUtils.isEmpty(bo.getName()), NewtabPageSettings::getName, entity.getName())
                .set(!StringUtils.isEmpty(bo.getConfigKey()), NewtabPageSettings::getConfigKey, entity.getConfigKey())
                .set(CollUtil.isNotEmpty(bo.getEffectiveUser()), NewtabPageSettings::getEffectiveUser, entity.getEffectiveUser())
                .set(CollUtil.isNotEmpty(bo.getEffectiveDept()), NewtabPageSettings::getEffectiveDept, entity.getEffectiveDept())
                .set(CollUtil.isNotEmpty(bo.getEffectiveRole()), NewtabPageSettings::getEffectiveRole, entity.getEffectiveRole())
                .set(bo.getEnabled() != null, NewtabPageSettings::getEnabled, entity.getEnabled())
                .set(bo.getIsDefault() != null, NewtabPageSettings::getIsDefault, entity.getIsDefault())
                .set(bo.getAppGridConfig() != null, NewtabPageSettings::getAppGridConfig, entity.getAppGridConfig())
                .set(bo.getDockConfig() != null, NewtabPageSettings::getDockConfig, entity.getDockConfig())
                .set(bo.getSidebarConfig() != null, NewtabPageSettings::getSidebarConfig, entity.getSidebarConfig())
                .set(bo.getTopbarLeftConfig() != null, NewtabPageSettings::getTopbarLeftConfig, entity.getTopbarLeftConfig())
                .set(bo.getTopbarRightConfig() != null, NewtabPageSettings::getTopbarRightConfig, entity.getTopbarRightConfig())
                .set(bo.getFolderConfig() != null, NewtabPageSettings::getFolderConfig, entity.getFolderConfig())
                .set(bo.getBackgroundConfig() != null, NewtabPageSettings::getBackgroundConfig, entity.getBackgroundConfig())
                .eq(NewtabPageSettings::getId, bo.getId());
        return baseMapper.update(null, wrapper) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public NewtabPageSettingsVo getById(Long id) {
        NewtabPageSettings entity = baseMapper.selectById(id);
        if (entity == null) return null;
        return convertEntityToVo(entity);
    }

    @Override
    public List<NewtabPageSettingsVo> queryPage(NewtabPageSettingsBo bo) {
        LambdaQueryWrapper<NewtabPageSettings> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(!StringUtils.isEmpty(bo.getName()), NewtabPageSettings::getName, bo.getName())
                .eq(bo.getEnabled() != null, NewtabPageSettings::getEnabled, bo.getEnabled())
                .eq(NewtabPageSettings::getDelFlag, 0)
                .orderByDesc(NewtabPageSettings::getCreateTime);
        List<NewtabPageSettings> list = baseMapper.selectList(wrapper);
        return list.stream().map(this::convertEntityToVo).toList();
    }

    @Override
    public NewtabPageSettingsVo getMatched() {
        // 获取默认配置或第一个启用的配置
        LambdaQueryWrapper<NewtabPageSettings> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabPageSettings::getEnabled, 1)
                .eq(NewtabPageSettings::getDelFlag, 0)
                .orderByDesc(NewtabPageSettings::getIsDefault)
                .last("LIMIT 1");
        NewtabPageSettings entity = baseMapper.selectOne(wrapper);
        if (entity == null) return null;
        return convertEntityToVo(entity);
    }

    /**
     * 个人页面设置的行键：config_key = 'user:' + userId。
     *
     * 20261020-chenweihua-为什么用 config_key 而不是 effective_user：
     * 本表的 effective_user 存的是 JSON 数组文本（如 ["123"]），
     * 拿它做等值查只能退化成 LIKE 子串匹配（"1" 会命中 "11"、"21"），
     * 跟其它配置表那种纯字符串列不是一回事，不能照抄。
     * 而 config_key 上有唯一索引（idx_newtab_page_settings_config_key，WHERE config_key IS NOT NULL），
     * 用它做个人行键天然保证「一人一行」，upsert 不会堆出重复行。
     * 约定的 'user:' 前缀也把个人行和全局行（config_key='default'）彻底隔开。
     */
    private static final String USER_CONFIG_KEY_PREFIX = "user:";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdateForCurrentUser(NewtabPageSettingsBo bo) {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return false;
        }
        String userConfigKey = USER_CONFIG_KEY_PREFIX + userId;

        LambdaQueryWrapper<NewtabPageSettings> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabPageSettings::getConfigKey, userConfigKey)
                .eq(NewtabPageSettings::getDelFlag, 0)
                .orderByDesc(NewtabPageSettings::getId)
                .last("LIMIT 1");
        NewtabPageSettings existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            convertBoToEntity(bo, existing);
            // 20261020-chenweihua-行键与归属一律以登录用户为准，不接受客户端覆盖：
            // 客户端若把 configKey 传成别的值，这一行就再也查不到了，
            // 下次保存会再插一行，表里堆出一串孤儿行。
            existing.setConfigKey(userConfigKey);
            existing.setEffectiveUser(JSON.toJSONString(Collections.singletonList(userId)));
            existing.setEnabled(1);
            // 个人行不是默认行：is_default 必须保持 0，
            // 否则 get-matched 会把这一行当成全局默认推给所有人。
            existing.setIsDefault(0);
            if (StringUtils.isEmpty(existing.getName())) {
                existing.setName("个人页面设置");
            }
            return baseMapper.updateById(existing) > 0;
        }

        NewtabPageSettings entity = new NewtabPageSettings();
        convertBoToEntity(bo, entity);
        entity.setConfigKey(userConfigKey);
        entity.setEffectiveUser(JSON.toJSONString(Collections.singletonList(userId)));
        entity.setEnabled(1);
        entity.setIsDefault(0);
        entity.setDelFlag(0);
        entity.setName(StringUtils.isEmpty(entity.getName()) ? "个人页面设置" : entity.getName());
        return baseMapper.insert(entity) > 0;
    }

    @Override
    public NewtabPageSettingsVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return null;
        }
        LambdaQueryWrapper<NewtabPageSettings> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabPageSettings::getConfigKey, USER_CONFIG_KEY_PREFIX + userId)
                .eq(NewtabPageSettings::getDelFlag, 0)
                .orderByDesc(NewtabPageSettings::getId)
                .last("LIMIT 1");
        return convertEntityToVo(baseMapper.selectOne(wrapper));
    }

    private void convertBoToEntity(NewtabPageSettingsBo bo, NewtabPageSettings entity) {
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        entity.setRemark(bo.getRemark());

        if (CollUtil.isNotEmpty(bo.getEffectiveUser())) {
            entity.setEffectiveUser(JSON.toJSONString(bo.getEffectiveUser()));
        }
        if (CollUtil.isNotEmpty(bo.getEffectiveDept())) {
            entity.setEffectiveDept(JSON.toJSONString(bo.getEffectiveDept()));
        }
        if (CollUtil.isNotEmpty(bo.getEffectiveRole())) {
            entity.setEffectiveRole(JSON.toJSONString(bo.getEffectiveRole()));
        }
        if (bo.getAppGridConfig() != null) {
            entity.setAppGridConfig(JSON.toJSONString(bo.getAppGridConfig()));
        }
        if (bo.getDockConfig() != null) {
            entity.setDockConfig(JSON.toJSONString(bo.getDockConfig()));
        }
        if (bo.getSidebarConfig() != null) {
            entity.setSidebarConfig(JSON.toJSONString(bo.getSidebarConfig()));
        }
        if (bo.getTopbarLeftConfig() != null) {
            entity.setTopbarLeftConfig(JSON.toJSONString(bo.getTopbarLeftConfig()));
        }
        if (bo.getTopbarRightConfig() != null) {
            entity.setTopbarRightConfig(JSON.toJSONString(bo.getTopbarRightConfig()));
        }
        if (bo.getFolderConfig() != null) {
            entity.setFolderConfig(JSON.toJSONString(bo.getFolderConfig()));
        }
        if (bo.getBackgroundConfig() != null) {
            entity.setBackgroundConfig(JSON.toJSONString(bo.getBackgroundConfig()));
        }
    }

    private NewtabPageSettingsVo convertEntityToVo(NewtabPageSettings entity) {
        // 20261020-chenweihua-空值守卫：get-current 在「该用户还没有个人行」时是正常业务场景
        // （首次进个人设置页必走这条路径），selectOne 返回 null 直接传进来会在这下面
        // entity.getEffectiveUser() 处抛 NPE，被 GlobalExceptionHandler 兜成 500 + ERROR 日志。
        // 在转换器入口一次性判空，get-current / get-matched / queryPage 所有调用方都受益，
        // 不必每个调用点各写一遍 if。返回 null 与 Controller 既有语义一致（无配置即 null）。
        if (entity == null) {
            return null;
        }
        NewtabPageSettingsVo vo = BeanUtil.copyProperties(entity, NewtabPageSettingsVo.class);

        if (StrUtil.isNotBlank(entity.getEffectiveUser())) {
            try { vo.setEffectiveUser(JSON.parseArray(entity.getEffectiveUser(), Long.class)); } catch (Exception e) { vo.setEffectiveUser(Collections.emptyList()); }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveDept())) {
            try { vo.setEffectiveDept(JSON.parseArray(entity.getEffectiveDept(), Long.class)); } catch (Exception e) { vo.setEffectiveDept(Collections.emptyList()); }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveRole())) {
            try { vo.setEffectiveRole(JSON.parseArray(entity.getEffectiveRole(), Long.class)); } catch (Exception e) { vo.setEffectiveRole(Collections.emptyList()); }
        }
        if (StrUtil.isNotBlank(entity.getAppGridConfig())) {
            try { vo.setAppGridConfig(JSON.parseObject(entity.getAppGridConfig(), java.util.Map.class)); } catch (Exception e) { vo.setAppGridConfig(null); }
        }
        if (StrUtil.isNotBlank(entity.getDockConfig())) {
            try { vo.setDockConfig(JSON.parseObject(entity.getDockConfig(), java.util.Map.class)); } catch (Exception e) { vo.setDockConfig(null); }
        }
        if (StrUtil.isNotBlank(entity.getSidebarConfig())) {
            try { vo.setSidebarConfig(JSON.parseObject(entity.getSidebarConfig(), java.util.Map.class)); } catch (Exception e) { vo.setSidebarConfig(null); }
        }
        if (StrUtil.isNotBlank(entity.getBackgroundConfig())) {
            try { vo.setBackgroundConfig(JSON.parseObject(entity.getBackgroundConfig(), java.util.Map.class)); } catch (Exception e) { vo.setBackgroundConfig(null); }
        }

        return vo;
    }
}
