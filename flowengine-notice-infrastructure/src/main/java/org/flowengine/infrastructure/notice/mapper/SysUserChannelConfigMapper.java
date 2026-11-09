package org.flowengine.infrastructure.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.notice.domain.model.entity.SysUserChannelConfig;

/**
 * 通知渠道开关配置 Mapper（读 system_user_config 表）
 * <p>
 * 20261109-chenweihua：这张表原本归「系统设置」模块（flowengine-app-admin）所有，
 * 但通知发送侧（notice 域）也要读它。与其让 notice 依赖 app-admin，
 * 不如在本模块建一个只读映射 —— 表结构是稳定的 per-user JSON 配置。
 *
 * @author chenweihua
 */
@Mapper
public interface SysUserChannelConfigMapper extends BaseMapper<SysUserChannelConfig> {
}
