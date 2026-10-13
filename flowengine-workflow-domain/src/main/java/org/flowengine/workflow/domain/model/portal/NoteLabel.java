package org.flowengine.workflow.domain.model.portal;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 笔记标签领域模型（对应 fe_note_label 表）
 * <p>
 * 字段与 {@code NoteLabelPO} 逐字同名同序：DTO 转换与前端 JSON 都按驼峰键取值，改名即破坏 API 契约。
 * <p>
 * 20261013-A0-2 lane A：application 层不再穿透 NoteLabelPO，改由本模型承载。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class NoteLabel {

    /** 主键ID */
    private Long id;

    /** 标签名称 */
    private String name;

    /** 标签颜色 */
    private String color;

    /** 标签图标 */
    private String icon;

    /** 所属用户ID（null表示系统标签） */
    private String userId;

    /** 排序值 */
    private Integer sortOrder;

    /** 使用次数 */
    private Integer useCount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
