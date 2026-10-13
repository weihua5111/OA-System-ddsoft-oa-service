package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 编号记录领域模型（对应 fe_wf_serial_record 表）
 * <p>
 * 用于记录每天/每月/每年的流水号。
 * 字段与 {@code SerialNumberRecordPO} 逐字同名、顺序一致：一对一无增减，
 * 避免 PO↔领域模型互转时静默漏字段。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SerialNumberRecord {

    /** 主键 */
    private Long id;

    /** 流程定义ID */
    private String definitionId;

    /** 周期标识: 日期格式(yyyyMMdd)/月份格式(yyyyMM)/年格式(yyyy)/GLOBAL */
    private String periodKey;

    /** 当前序列值 */
    private Long currentValue;

    /** 最大序列值 */
    private Long maxValue;

    /** 删除标志: 0-未删除, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;
}
