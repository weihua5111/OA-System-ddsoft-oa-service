package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 表单宏领域模型（对应 fe_wf_form_macro 表）
 * <p>
 * 字段与 {@code FormMacroPO} 逐字同名、顺序一致：一对一无增减，
 * 避免 PO↔领域模型互转时静默漏字段。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormMacro {

    /** 主键 */
    private Long id;

    /** 宏业务ID */
    private String macroId;

    /** 宏名称 */
    private String name;

    /** 宏类型 */
    private String type;

    /** 计算公式 */
    private String formula;

    /** 配置JSON（原样搬运，解析归应用层职责） */
    private String configJson;

    /** 预览HTML */
    private String previewHtml;

    /** 状态: 1-启用 */
    private Integer status;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除, 1-已删除 */
    private Integer delFlag;
}
