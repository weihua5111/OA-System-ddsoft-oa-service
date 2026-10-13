package org.flowengine.workflow.domain.model.portal;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 桌面配置领域模型（对应 fe_desktop_config 表）
 * <p>
 * 字段与 {@code DesktopConfigPO} 逐字同名：DTO 转换与前端 JSON 都按驼峰键取值，改名即破坏 API 契约。
 * <p>
 * 20261013-A0-2 lane A：application 层不再穿透 DesktopConfigPO，改由本模型承载。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class DesktopConfig {

    /** 主键ID */
    private Long id;

    /** 所属用户ID（null表示公共配置） */
    private String userId;

    /** 配置类型：1=快捷方式，2=组件布局，3=主题配置 */
    private Integer configType;

    /** 配置名称 */
    private String configName;

    /** 配置数据（JSON格式，存储快捷方式/布局/主题的具体配置） */
    private String configData;

    /** 是否默认配置：0=否，1=是 */
    private Integer isDefault;

    /** 排序值 */
    private Integer sortOrder;

    /** 配置状态：0=禁用，1=启用 */
    private Integer status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
