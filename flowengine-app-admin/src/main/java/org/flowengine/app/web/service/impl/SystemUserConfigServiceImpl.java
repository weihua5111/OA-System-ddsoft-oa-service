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

import java.util.List;
import java.util.Set;

/**
 * 用户配置服务实现
 *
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
        "browser-access-monitoring",     // 访问监控当前生效值
        // 的「应用布局态」：
        // modules/app store 的暗色模式 / 布局 / 组件尺寸 / 固定菜单 / Element 主题色。
        // 这几项原先只落 wsCache（localStorage），换电脑登录同一账号不会跟着走，
        // 而水印颜色（useWatermark）、ECharts 主题（Echart.vue）、分页尺寸（Pagination）
        // 都直接读它们，属于真实的跨机不同步。
        "app-ui-state",
        // 的「协议同意状态」：
        // 登录页的「已阅读并同意」勾选，原先只落 localStorage 的 eulaAgreed，
        // 换电脑登录同一账号要重新勾一次。它是用户主动选择（不是凭据/连接参数/运维数据），
        // 按「数据都存后台」的口径应当跟着账号走，故接这条通用 per-user 通道。
        // 语义为账号级：同一账号只有一份，在任一台机器取消勾选，其它机器也跟着取消。
        "eula"
    );

    /** 单条配置上限 1MB，超出直接拒绝 */
    private static final int MAX_CONTENT_LENGTH = 1024 * 1024;

    @Override
    public List<SystemUserConfigVo> listByCurrentUser() {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<SystemUserConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemUserConfig::getUserId, userId);
        wrapper.in(SystemUserConfig::getConfigType, ALLOWED_CONFIG_TYPES);
        wrapper.orderByAsc(SystemUserConfig::getConfigType);
        return baseMapper.selectList(wrapper).stream().map(this::convertToVo).toList();
    }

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