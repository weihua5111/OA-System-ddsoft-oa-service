package org.flowengine.workflow.infrastructure.portal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 桌面配置持久化对象
 * 对应表：fe_desktop_config
 */
@Data
@TableName("fe_desktop_config")
public class DesktopConfigPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属用户ID（null表示公共配置）
     */
    private String userId;

    /**
     * 配置类型：1=快捷方式，2=组件布局，3=主题配置
     */
    private Integer configType;

    /**
     * 配置名称
     */
    private String configName;

    /**
     * 配置数据（JSON格式，存储快捷方式/布局/主题的具体配置）
     */
    private String configData;

    /**
     * 是否默认配置：0=否，1=是
     */
    private Integer isDefault;

    /**
     * 排序值
     */
    private Integer sortOrder;

    /**
     * 配置状态：0=禁用，1=启用
     */
    private Integer status;

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
