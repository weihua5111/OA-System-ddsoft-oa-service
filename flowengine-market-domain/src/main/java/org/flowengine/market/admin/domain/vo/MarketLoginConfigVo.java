package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 登录配置 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketLoginConfigVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 系统ID */
    private String systemId;

    /** 配置键 */
    private String configKey;

    /** 配置值 */
    private String configValue;

    /** 配置类型: login-登录方式 style-登录样式 */
    private String configType;

    /** 排序 */
    private Integer sortOrder;

    /** 状态: 0-停用 1-启用 */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
