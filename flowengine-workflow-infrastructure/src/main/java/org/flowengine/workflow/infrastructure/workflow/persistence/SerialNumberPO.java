package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 编号配置持久化对象 - 对应 fe_wf_serial_number 表
 * 支持高性能分布式存储
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_serial_number")
public class SerialNumberPO {

    // ==================== 主键和业务ID ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    private String definitionId;

    // ==================== 编号格式配置 ====================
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

    // ==================== 序列配置 ====================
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

    // ==================== 重置策略 ====================
    /** 重置类型: NEVER-永不, DAILY-每天, MONTHLY-每月, YEARLY-每年 */
    private String resetType;

    // ==================== 表达式配置 ====================
    /** 工作名称表达式 */
    private String workNameExpression;

    // ==================== 编辑删除和审计 ====================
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

    // ==================== JSON配置存储 ====================
    /** 完整配置JSON (兼容oa-jees…系统) */
    @TableField(exist = false)
    private String config;

    // ==================== 常量定义 ====================
    interface FormatType {
        String DATE = "DATE";
        String MONTH = "MONTH";
        String YEAR = "YEAR";
        String SEQ = "SEQ";
        String CUSTOM = "CUSTOM";
    }

    interface ResetType {
        String NEVER = "NEVER";
        String DAILY = "DAILY";
        String MONTHLY = "MONTHLY";
        String YEARLY = "YEARLY";
    }
}
