package org.flowengine.infrastructure.report.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 报表数据源持久化对象
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@TableName("fe_report_datasource")
public class ReportDatasourcePO {

    /**
     * 数据源ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long datasourceId;

    /**
     * 数据源名称
     */
    private String datasourceName;

    /**
     * 数据源编码
     */
    private String datasourceCode;

    /**
     * 数据源类型
     */
    private String datasourceType;

    /**
     * 数据库连接配置
     */
    private String connectionConfig;

    /**
     * 连接池配置
     */
    private String poolConfig;

    /**
     * 是否启用
     */
    private Boolean enabled;

    /**
     * 连接测试结果
     */
    private String testResult;

    /**
     * 最后测试时间
     */
    private LocalDateTime lastTestTime;

    /**
     * 数据源描述
     */
    private String description;

    /**
     * 使用该数据源的报表数量
     */
    private Integer reportCount;

    /**
     * 创建者ID
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者ID
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标记
     */
    @TableLogic
    private Boolean delFlag;

    /**
     * 租户ID
     */
    private Long tenantId;
}