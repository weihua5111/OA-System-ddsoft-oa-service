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
import java.util.Map;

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
        // 20261020-chenweihua-必须显式排除这 10 个字段，不能让 BeanUtil 自动拷贝。
        //
        // 实体里它们是 JSON 文本（String），VO 里是 Map / List<Long>，
        // Hutool 的 BeanUtil.copyProperties 会尝试做类型转换，
        // 而 String -> Map 的转换器直接抛：
        //   java.lang.UnsupportedOperationException: Unsupported toMap value type: java.lang.String
        //
        // 后果（实测）：只要这一行的 7 个 JSON 配置列有任意一个非空，
        // get-current / get-matched / page 三个读接口**全部 500**。
        // 个人行（config_key='user:'+userId）的 7 列在客户端「保存页面设置」时必然被写满，
        // 于是表现为：POST /newtab/page-settings/save-or-update 返回 200（数据确实落库了），
        // 但 GET /newtab/page-settings/get-current 抛 500；
        // 客户端 getCurrentPageSettingsConfig 又 .catch(() => null) 把它吞成 null，
        // 最终表现就是「页面设置保存提示成功，但读回来永远是默认值，换电脑更是恢复默认」。
        //
        // 这 10 个字段在下面手工赋值（JSON 文本 -> Map/List），不走自动拷贝。
        NewtabPageSettingsVo vo = BeanUtil.copyProperties(entity, NewtabPageSettingsVo.class,
                "effectiveUser", "effectiveDept", "effectiveRole",
                "appGridConfig", "dockConfig", "sidebarConfig",
                "topbarLeftConfig", "topbarRightConfig", "folderConfig", "backgroundConfig");

        if (StrUtil.isNotBlank(entity.getEffectiveUser())) {
            try { vo.setEffectiveUser(JSON.parseArray(entity.getEffectiveUser(), Long.class)); } catch (Exception e) { vo.setEffectiveUser(Collections.emptyList()); }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveDept())) {
            try { vo.setEffectiveDept(JSON.parseArray(entity.getEffectiveDept(), Long.class)); } catch (Exception e) { vo.setEffectiveDept(Collections.emptyList()); }
        }
        if (StrUtil.isNotBlank(entity.getEffectiveRole())) {
            try { vo.setEffectiveRole(JSON.parseArray(entity.getEffectiveRole(), Long.class)); } catch (Exception e) { vo.setEffectiveRole(Collections.emptyList()); }
        }
        // 20261020-chenweihua-7 个配置列一个都不能漏：原来只解析了 4 个，
        // topbarLeft / topbarRight / folder 三个在排除自动拷贝后会一直是 null。
        vo.setAppGridConfig(parseJsonMap(entity.getAppGridConfig()));
        vo.setDockConfig(parseJsonMap(entity.getDockConfig()));
        vo.setSidebarConfig(parseJsonMap(entity.getSidebarConfig()));
        vo.setTopbarLeftConfig(parseJsonMap(entity.getTopbarLeftConfig()));
        vo.setTopbarRightConfig(parseJsonMap(entity.getTopbarRightConfig()));
        vo.setFolderConfig(parseJsonMap(entity.getFolderConfig()));
        vo.setBackgroundConfig(parseJsonMap(entity.getBackgroundConfig()));

        return vo;
    }

    /**
     * 20261020-chenweihua-JSON 文本 -> Map 的统一解析。
     *
     * <p>空串 / 空白 / null 一律返回 null（VO 字段留空，前端按「没有这一段配置」处理）；
     * 解析失败也返回 null 而不是抛异常——读路径上一次脏数据不该让整个接口 500。</p>
     */
    private Map<String, Object> parseJsonMap(String raw) {
        if (StrUtil.isBlank(raw)) {
            return null;
        }
        try {
            return JSON.parseObject(raw, java.util.Map.class);
        } catch (Exception e) {
            log.warn("页面设置 JSON 列解析失败，按空处理: {}", e.getMessage());
            return null;
        }
    }
}
