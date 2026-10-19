package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.entity.SystemUserConfig;
import org.flowengine.app.web.domain.vo.SystemUserConfigVo;
import org.flowengine.app.web.mapper.SystemUserConfigMapper;
import org.flowengine.app.web.service.ISystemUserConfigService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.util.Set;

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

    /** 允许的配置类型，防止任意字符串写入导致数据混乱（既有 oa-web 值与 oa-electron 新值并存，追加而非替换） */
    private static final Set<String> ALLOWED_CONFIG_TYPES = Set.of(
        // —— 库内既有值（20261019 SELECT DISTINCT config_type 实测）——
        "account",                       // 账户设置
        "contextmenu",                   // 右键菜单
        "float",                         // 悬浮球
        "im",                            // IM 设置
        "notification",                  // 通知设置
        "site",                          // 基础设置
        "workbench",                     // 工作台设置
        // —— oa-electron 新增 11 项（04 手册第 4 章）——
        "theme-preference",              // 个人主题
        "tab-session",                   // 标签页会话
        "split-screen",                  // 分屏布局
        "shortcut",                      // 快捷键
        "security-config",               // 安全开关
        "browser-basic",                 // 基础设置当前生效值
        "browser-tabbar",                // 标签栏当前生效值
        "browser-contextmenu",           // 右键菜单当前生效值
        "browser-float",                 // 悬浮球当前生效值
        "browser-blacklist-whitelist",   // 黑白名单当前生效值
        "browser-access-monitoring"      // 访问监控当前生效值
    );

    /** 单条配置上限 1MB，超出直接拒绝 */
    private static final int MAX_CONTENT_LENGTH = 1024 * 1024;

    @Override
    public SystemUserConfigVo get(String configType) {
        // 白名单外的类型按空处理（前端据此走本地默认值），不报错
        if (!ALLOWED_CONFIG_TYPES.contains(configType)) {
            return null;
        }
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
        if (!ALLOWED_CONFIG_TYPES.contains(configType)) {
            throw new ServiceException("不支持的配置类型: " + configType);
        }
        if (configContent != null && configContent.length() > MAX_CONTENT_LENGTH) {
            throw new ServiceException("配置内容超出大小限制");
        }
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