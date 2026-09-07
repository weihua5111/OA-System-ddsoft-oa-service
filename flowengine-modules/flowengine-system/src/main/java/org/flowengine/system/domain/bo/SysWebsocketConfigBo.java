package org.flowengine.system.domain.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

/**
 * WebSocket限流配置业务对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysWebsocketConfigBo extends BaseEntity {

    /**
     * 配置主键
     */
    private Long id;

    /**
     * 配置键
     */
    private String configKey;

    /**
     * 配置值
     */
    private Long configValue;

    /**
     * 配置描述
     */
    private String configDesc;

    /**
     * 默认值
     */
    private Long defaultValue;

    /**
     * 最小值
     */
    private Long minValue;

    /**
     * 最大值
     */
    private Long maxValue;

    /**
     * 备注
     */
    private String remark;

}
