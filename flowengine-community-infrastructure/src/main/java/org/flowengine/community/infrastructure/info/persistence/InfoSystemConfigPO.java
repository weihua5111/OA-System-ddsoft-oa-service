package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;

/**
 * 信息系统配置表
 * <p>
 * 存储信息平台的各种配置（首页栏目配置、发布栏目配置等）。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_system_config")
public class InfoSystemConfigPO extends CommunityBasePO {

    /** 配置键（home_config / publish_config） */
    private String configKey;

    /** 配置值（JSON 字符串） */
    private String configValue;

    /** 配置说明 */
    private String remark;
}
