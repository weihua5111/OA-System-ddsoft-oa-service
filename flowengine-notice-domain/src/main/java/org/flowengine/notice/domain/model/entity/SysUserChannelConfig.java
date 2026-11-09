package org.flowengine.notice.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户通知渠道开关配置（system_user_config 表的 notification 行）
 * <p>
 * 20261109-chenweihua：对应「/svc/basic → 通知」页面的三个渠道开关，
 * {@code config_content} 是 JSON：{@code {"im":true,"sms":false,"msg":true}}。
 *
 * @author chenweihua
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
}
