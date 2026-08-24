package org.flowengine.infrastructure.report.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 报表设计持久化对象
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@TableName("fe_report_design")
public class ReportDesignPO {

    /**
     * 报表ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long reportId;

    /**
     * 报表名称
     */
    private String reportName;

    /**
     * 报表编码
     */
    private String reportCode;

    /**
     * 报表分类ID
     */
    private Long categoryId;

    /**
     * 报表类型：TABLE-表格报表 CHART-图表报表 MIXED-混合报表
     */
    private String reportType;

    /**
     * 报表描述
     */
    private String description;

    /**
     * 报表内容（JSON格式）
     */
    private String content;

    /**
     * 报表模板文件路径
     */
    private String templatePath;

    /**
     * 数据源ID
     */
    private Long datasourceId;

    /**
     * 数据源类型
     */
    private String datasourceType;

    /**
     * 数据源配置
     */
    private String datasourceConfig;

    /**
     * 封面图片URL
     */
    private String coverImage;

    /**
     * 报表状态
     */
    private String status;

    /**
     * 是否公开访问
     */
    private Boolean isPublic;

    /**
     * 访问权限配置
     */
    private String permissionConfig;

    /**
     * 访问次数
     */
    private Long viewCount;

    /**
     * 最后访问时间
     */
    private LocalDateTime lastViewTime;

    /**
     * 设计器版本
     */
    private String designerVersion;

    /**
     * 扩展配置
     */
    private String extendConfig;

    /**
     * 排序号
     */
    private Integer sortOrder;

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