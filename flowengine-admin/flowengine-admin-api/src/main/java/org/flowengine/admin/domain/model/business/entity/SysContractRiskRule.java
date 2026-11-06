package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合同风险自动识别规则实体
 *
 * <p>20261106-chenweihua 全局规则表（不挂合同），供 {@code GET /risk/{contractId}/scan}
 * 读取后结合合同实际数据（到期、逾期、收付比例）扫出候选风险。notify_users 存 JSON 串
 * （用户ID数组），前端负责序列化，数据库只存原文不进实体翻译。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_risk_rule")
public class SysContractRiskRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 条件类型：临期天数 */
    public static final String CONDITION_EXPIRE_DAYS = "expire_days";

    /** 条件类型：逾期 */
    public static final String CONDITION_OVERDUE = "overdue";

    /** 条件类型：金额比例 */
    public static final String CONDITION_AMOUNT_RATIO = "amount_ratio";

    /** 条件类型：人工 */
    public static final String CONDITION_MANUAL = "manual";

    /** 启用 */
    public static final String ENABLE_ON = "1";

    /** 停用 */
    public static final String ENABLE_OFF = "0";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String ruleName;

    /** 命中后生成的风险类别：amount|deadline|compliance|performance|credit */
    private String category;

    /** expire_days|overdue|amount_ratio|manual */
    private String conditionType;

    /** 阈值天数（expire_days/overdue 用） */
    private Integer thresholdDays;

    /** 阈值金额（amount_ratio 用） */
    private BigDecimal thresholdAmount;

    /** 命中后生成的等级：low|medium|high|extreme */
    private String level;

    /** 通知人员（用户ID数组 JSON 串） */
    private String notifyUsers;

    /** 0-停用，1-启用 */
    private String enable;

    private String description;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String remark;
}