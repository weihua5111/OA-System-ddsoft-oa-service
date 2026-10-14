package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户印章图片领域模型 - 对应 fe_wf_user_stamp_png 表
 * <p>
 * 字段与 {@code UserStampPngPO} 逐字同名同序。
 * <p>
 * <b>为什么不复用 {@link WorkflowStamp}</b>：{@code WorkflowStamp} 落 fe_workflow_stamp
 * （流程印章，userId 为 Long，图片地址字段名为 stampPath，宽度/高度显式建模）；
 * 本模型落 fe_wf_user_stamp_png（用户印章，userId 为 String，图片地址字段名为 stampUrl，
 * 无宽高列），二者是两张表两套语义，不可合并。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserStampPng {

    /** 主键 */
    private Long id;

    /** 用户ID */
    private String userId;

    /** 用户名 */
    private String userName;

    /** 印章名称 */
    private String stampName;

    /** 印章图片URL */
    private String stampUrl;

    /** 是否默认: 0-否, 1-是 */
    private Integer isDefault;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
