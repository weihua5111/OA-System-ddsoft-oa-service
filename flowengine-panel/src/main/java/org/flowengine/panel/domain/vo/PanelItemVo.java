package org.flowengine.panel.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面板项视图对象
 *
 * @author 陈伟华
 */
@Data
public class PanelItemVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 面板配置ID */
    private String configId;

    /** 项名称 */
    private String itemName;

    /** 项编码 */
    private String itemCode;

    /** 项类型: 1-统计卡片 2-图表 3-列表 4-快捷入口 5-待办事项 6-日历 7-公告 8-自定义 */
    private Integer itemType;

    /** 项类型名称 */
    private String itemTypeName;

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
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
