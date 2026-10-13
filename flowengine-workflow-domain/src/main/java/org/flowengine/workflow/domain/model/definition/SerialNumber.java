package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 编号配置领域模型（对应 fe_wf_serial_number 表）
 * <p>
 * 字段与 {@code SerialNumberPO} 逐字同名、顺序一致：一对一无增减，
 * 避免 PO↔领域模型互转时静默漏字段。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SerialNumber {

    /** 主键 */
    private Long id;

    /** 流程定义ID */
    private String definitionId;

    /** 编号前缀 */
    private String prefix;

    /** 编号格式: DATE-日期, MONTH-月份, YEAR-年格式, SEQ-序列号, CUSTOM-自定义 */
    private String formatType;

    /** 日期格式 (当formatType为DATE/MONTH/YEAR时有意义) */
    private String dateFormat;

    /** 序列号长度(默认6位) */
    private Integer sequenceLength;

    /** 编号模板 (支持占位符: {PREFIX},{DATE},{SEQ},{MONTH},{YEAR}) */
    private String numberTemplate;

    /** 当前序列值 */
    private Long currentSequence;

    /** 起始值 */
    private Long startValue;

    /** 步长 */
    private Integer step;

    /** 最大值 */
    private Long maxValue;

    /** 是否启用 */
    private Boolean isEnabled;

    /** 重置类型: NEVER-永不, DAILY-每天, MONTHLY-每月, YEARLY-每年 */
    private String resetType;

    /** 工作名称表达式 */
    private String workNameExpression;

    /** 删除标志: 0-未删除, 1-已删除 */
    private Integer delFlag;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    /** 完整配置JSON (兼容oa-jees…系统) */
    private String config;
}
