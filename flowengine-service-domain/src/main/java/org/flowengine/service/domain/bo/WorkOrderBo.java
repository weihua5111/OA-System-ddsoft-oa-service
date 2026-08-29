package org.flowengine.service.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.service.domain.entity.WorkOrder;

import java.time.LocalDateTime;

/**
 * 工单业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = WorkOrder.class, reverseConvertGenerate = false)
public class WorkOrderBo extends BaseEntity {

    /** 工单ID */
    private Long id;

    /** 标题 */
    @NotBlank(message = "工单标题不能为空")
    @Size(max = 200, message = "工单标题长度不能超过200个字符")
    private String title;

    /** 内容 */
    @NotBlank(message = "工单内容不能为空")
    private String content;

    /** 类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 优先级 (1-低 2-中 3-高 4-紧急) */
    @NotNull(message = "优先级不能为空")
    private Integer priority;

    /** 期望完成时间 */
    private LocalDateTime expectTime;

    /** 处理人ID */
    private Long handleUserId;

    /** 处理人名称 */
    private String handleUserName;
}
