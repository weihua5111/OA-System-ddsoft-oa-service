package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 印章领域模型 - 对应 fe_workflow_stamp 表
 * <p>
 * 字段与 {@code WorkflowStampPO} 逐字同名同序。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowStamp {

    /** 主键 */
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 印章名称 */
    private String stampName;

    /** 印章图片路径 */
    private String stampPath;

    /** 印章类型: PERSONAL-个人, COMPANY-公司 */
    private String stampType;

    /** 是否默认: 0-否, 1-是 */
    private Boolean isDefault;

    /** 宽度 */
    private Integer width;

    /** 高度 */
    private Integer height;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
