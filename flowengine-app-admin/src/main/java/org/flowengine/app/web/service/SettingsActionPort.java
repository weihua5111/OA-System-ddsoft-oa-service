package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.vo.SystemUserConfigVo;

import java.util.List;

/**
 * 基础设置页（/svc/basic）用户配置的 AI 原生执行端口：传统 REST 与 Action Gateway 共用的单一业务语义入口。
 *
 * <p>只读写当前登录用户自己的配置（按登录态 userId + 租户上下文隔离），不接收调用方传入的 userId；
 * 允许的 configType 白名单、内容大小上限等既有校验复用 {@link ISystemUserConfigService}。
 * 写操作在同一事务内写 ai_outbox_event（UserConfigSaved）。
 */
public interface SettingsActionPort {

    /** 查询当前登录用户已保存的全部配置（QUERY，L0）。 */
    List<SystemUserConfigVo> listCurrentUserConfigs();

    /** 查询当前登录用户指定类型的配置（QUERY，L0）；白名单外类型返回 null（与旧接口一致）。 */
    SystemUserConfigVo getCurrentUserConfig(String configType);

    /**
     * 保存或更新当前登录用户指定类型的配置（COMMAND，L2）：仅允许写当前登录用户自己的配置，
     * 同一事务写 ai_outbox_event 的 UserConfigSaved 事件，失败整体回滚。
     *
     * @param configType    配置类型（必须在服务端白名单内）
     * @param configContent 配置内容 JSON 字符串
     * @param requestKey    调用方幂等键（可空，仅记入事件关联；AI 路径幂等由 Action Gateway 强制）
     */
    SystemUserConfigVo saveCurrentUserConfig(String configType, String configContent, String requestKey);
}
