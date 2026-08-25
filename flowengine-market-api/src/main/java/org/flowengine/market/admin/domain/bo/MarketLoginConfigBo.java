package org.flowengine.market.admin.domain.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 登录配置 Bo
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketLoginConfigBo extends PageQuery {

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

    /** 状态: 0-停用 1-启用 */
    private String status;

    /** 排序号 */
    private Integer sortOrder;
}
