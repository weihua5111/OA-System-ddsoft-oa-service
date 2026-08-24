package org.flowengine.bi.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * BI报表配置实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("bi_report")
public class BiReport implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 报表ID */
    private Long id;

    /** 报表名称 */
    private String reportName;

    /** 报表编码 */
    private String reportCode;

    /** 报表类型: 1-数据报表 2-图表报表 3-混合报表 */
    private Integer reportType;

    /** 数据来源: 1-OA数据 2-流程数据 3-业务数据 */
    private Integer dataSource;

    /** 自定义SQL(管理员专用) */
    private String sqlContent;

    /** 图表配置JSON(ECharts配置) */
    private String configJson;

    /** 刷新间隔(秒,0表示不刷新) */
    private Integer refreshInterval;

    /** 是否启用缓存: 0-否 1-是 */
    private Integer cacheEnabled;

    /** 缓存过期时间(秒) */
    private Integer cacheExpire;

    /** 状态: 0-正常 1-停用 */
    private Integer status;

    /** 排序 */
    private Integer sort;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-存在 1-删除 */
    @TableLogic
    private String delFlag;

    /** 备注 */
    private String remark;
}
