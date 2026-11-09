package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 企业微信服务页配置实体。
 *
 * <p>主键固定为 config_key，整表只有一行；不继承 BaseEntity 是因为该表没有
 * del_flag / tenant_id 等基类字段，继承后自动填充器会往不存在的列写值。</p>
 */
@Data
@TableName("sys_wecom_services_config")
public class WecomServicesConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String configKey;

    private String carouselId;

    private String infoColumnId;

    /** 帮助中心独立绑定栏目：与「即将上线功能」分开配置，避免两块列表永远相同 */
    private String helpColumnId;

    private String serviceImage;

    private String serviceHtml;

    private String appIds;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
