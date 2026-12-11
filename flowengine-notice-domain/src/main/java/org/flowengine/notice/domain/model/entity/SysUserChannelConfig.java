package org.flowengine.notice.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 用户通知渠道开关配置（system_user_config 表的 notification 行）
 * <p>
 * 对应「/svc/basic → 通知」页面的三个渠道开关，
 * {@code config_content} 是 JSON：{@code {"im":true,"sms":false,"msg":true}}。
 *
 */
@Data
@Accessors(chain = true)
@TableName("system_user_config")
public class SysUserChannelConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    /** 用户 ID */
    private Long userId;
    /** 配置类型；渠道开关固定为 notification */
    private String configType;
    /** 配置内容（JSON 字符串） */
    private String configContent;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String tenantId;

    /**
     * 20261212-chenweihua
     * 渠道开关判定单一真源：「没配」不等于「关了」，未配置（缺键或 null）按开启处理，
     * 宁可多发不要静默丢失。原先应用服务/渠道服务各写一遍，收进实体。
     */
    public static boolean isOn(Map<String, Boolean> switches, String channel) {
        Boolean value = switches.get(channel);
        return value == null || value;
    }
}
