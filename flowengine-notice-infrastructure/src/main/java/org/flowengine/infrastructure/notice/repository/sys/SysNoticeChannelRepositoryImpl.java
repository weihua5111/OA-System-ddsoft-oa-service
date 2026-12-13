package org.flowengine.infrastructure.notice.repository.sys;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.infrastructure.notice.mapper.SysUserChannelConfigMapper;
import org.flowengine.infrastructure.notice.persistence.SysUserChannelConfigPO;
import org.flowengine.infrastructure.notice.persistence.converter.SysUserChannelConfigConverter;
import org.flowengine.notice.domain.model.entity.SysUserChannelConfig;
import org.flowengine.notice.domain.repository.sys.SysNoticeChannelRepository;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.Map;

/**
 * 通知渠道开关配置仓储实现（PostgreSQL / MyBatis → system_user_config）
 *
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class SysNoticeChannelRepositoryImpl implements SysNoticeChannelRepository {

    /** 渠道开关的配置类型 */
    private static final String CONFIG_TYPE_NOTIFICATION = "notification";

    /** 三个渠道开关在 JSON 里的键 */
    private static final String KEY_IM = "im";
    private static final String KEY_SMS = "sms";
    private static final String KEY_MSG = "msg";

    private final SysUserChannelConfigMapper mapper;

    @Override
    public Map<String, Boolean> findChannelSwitches(String userId) {
        Map<String, Boolean> result = new HashMap<>(4);
        if (userId == null || userId.isBlank()) {
            return result;
        }
        Long uid;
        try {
            uid = Long.valueOf(userId.trim());
        } catch (NumberFormatException e) {
            // 用户 ID 不是数字（外部账号体系）：没有配置记录，按默认开启处理
            log.debug("[SysNoticeChannel] 用户ID非数字，跳过渠道开关读取: {}", userId);
            return result;
        }
        LambdaQueryWrapper<SysUserChannelConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUserChannelConfigPO::getUserId, uid);
        wrapper.eq(SysUserChannelConfigPO::getConfigType, CONFIG_TYPE_NOTIFICATION);
        wrapper.last("LIMIT 1");
        SysUserChannelConfigPO po = mapper.selectOne(wrapper);
        SysUserChannelConfig entity = SysUserChannelConfigConverter.toDomain(po);
        if (entity == null || entity.getConfigContent() == null || entity.getConfigContent().isBlank()) {
            return result;
        }
        try {
            Map<String, Object> raw = JsonUtils.parseMap(entity.getConfigContent());
            if (raw == null) {
                return result;
            }
            putIfBoolean(result, KEY_IM, raw.get(KEY_IM));
            putIfBoolean(result, KEY_SMS, raw.get(KEY_SMS));
            putIfBoolean(result, KEY_MSG, raw.get(KEY_MSG));
        } catch (Exception e) {
            // 配置内容不是合法 JSON：按「默认开启」处理，不因为配置坏了就不发消息
            log.warn("[SysNoticeChannel] 通知渠道配置解析失败，按默认开启处理: {}", e.getMessage());
        }
        return result;
    }

    /** 只有值确实是布尔型时才写入，缺失或类型不对的键保持「未配置」语义 */
    private void putIfBoolean(Map<String, Boolean> target, String key, Object value) {
        if (value instanceof Boolean bool) {
            target.put(key, bool);
        }
    }
}
