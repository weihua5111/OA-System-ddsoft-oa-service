package org.flowengine.panel.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面板项实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("panel_item")
public class PanelItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 面板配置ID */
    private String configId;

    /** 项名称 */
    private String itemName;

    /** 项编码 */
    private String itemCode;

    /** 项类型: 1-统计卡片 2-图表 3-列表 4-快捷入口 5-待办事项 6-日历 7-公告 8-自定义 */
    private Integer itemType;

    /** 数据源配置(JSON) */
    private String dataSource;

    /** 数据接口URL */
    private String dataUrl;

    /** 刷新间隔(秒) */
    private Integer refreshInterval;

    /** 尺寸类型: small/medium/large */
    private String sizeType;

    /** 宽度 */
    private Integer width;

    /** 高度 */
    private Integer height;

    /** 位置X坐标 */
    private Integer positionX;

    /** 位置Y坐标 */
    private Integer positionY;

    /** 排序号 */
    private Integer sortOrder;

    /** 样式配置JSON */
    private String styleJson;

    /** 是否显示: 0-隐藏 1-显示 */
    private Integer visible;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;
}
