package org.flowengine.workflow.domain.model.step;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * OA 步骤领域模型 - 对应 fe_wf_oa_step 表
 * <p>
 * 字段与 {@code OaStepPO} 逐字同名同序，保留 modelid / stepid / ordnum / vstepid 这一历史小写命名，
 * 不做任何驼峰化"优化"，否则会与既有自定义 SQL 的参数名脱节。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OaStep {

    /** 主键 */
    private Long id;

    /** 模型ID */
    private String modelid;

    /** 步骤ID */
    private String stepid;

    /** 步骤名称 */
    private String name;

    /** 排序号 */
    private Integer ordnum;

    /** 虚拟步骤ID */
    private Integer vstepid;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
