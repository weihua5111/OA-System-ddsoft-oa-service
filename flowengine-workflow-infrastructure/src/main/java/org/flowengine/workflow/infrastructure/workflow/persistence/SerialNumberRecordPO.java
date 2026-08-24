package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 编号记录持久化对象 - 对应 fe_wf_serial_record 表
 * 用于记录每天/每月/每年的流水号
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_serial_record")
public class SerialNumberRecordPO {

    // ==================== 主键和业务ID ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    private String definitionId;

    // ==================== 周期配置 ====================
    /** 周期标识: 日期格式(yyyyMMdd)/月份格式(yyyyMM)/年格式(yyyy)/GLOBAL */
    private String periodKey;

    // ==================== 序列值 ====================
    /** 当前序列值 */
    private Long currentValue;

    /** 最大序列值 */
    private Long maxValue;

    // ==================== 审计字段 ====================
    /** 删除标志: 0-未删除, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;
}
