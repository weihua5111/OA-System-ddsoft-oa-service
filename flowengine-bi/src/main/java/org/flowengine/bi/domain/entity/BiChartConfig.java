package org.flowengine.bi.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * BI图表配置实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("bi_chart_config")
public class BiChartConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 图表配置ID */
    private Long id;

    /** 报表ID */
    private Long reportId;

    /** 图表名称 */
    private String chartName;

    /** 图表类型: line/bar/pie/area/gauge/map/radar */
    private String chartType;

    /** 查询SQL或API */
    private String dataQuery;

    /** X轴字段 */
    private String xAxisField;

    /** Y轴字段 */
    private String yAxisField;

    /** 系列字段 */
    private String seriesField;

    /** 图例字段 */
    private String legendField;

    /** 配色方案 */
    private String colorScheme;

    /** ECharts完整配置JSON */
    private String configJson;

    /** 宽度 */
    private Integer width;

    /** 高度 */
    private Integer height;

    /** 位置 */
    private String position;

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
