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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 合同风险预警实体
 *
 * <p>20261106-chenweihua 字段与方案 §5 WP02 表列逐一对应，靠 MyBatis-Plus 驼峰自动映射直出
 * JSON，不写 VO（同 {@link SysContractInvoice} 头注）：categoryName/levelName/statusName
 * 码值中文名不建列（规范铁律 5），由 {@code SysContractRiskAppService} 现算返回。</p>
 *
 * <p>risk_value 与 level 都由服务端按 {@code probability * impact} 与阈值 20/15/10 推导，
 * 不采信前端传值：等级阈值只允许存在一处（服务端），避免前后端两处各算一遍后漂移。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_risk")
public class SysContractRisk implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 风险状态：待处理 */
    public static final String STATUS_PENDING = "pending";

    /** 风险状态：处理中 */
    public static final String STATUS_HANDLING = "handling";

    /** 风险状态：已评估 */
    public static final String STATUS_ASSESSED = "assessed";

    /** 风险状态：已解决 */
    public static final String STATUS_RESOLVED = "resolved";

    /** 风险状态：已关闭 */
    public static final String STATUS_CLOSED = "closed";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;

    /** 风险标题 */
    private String title;

    /** amount-金额风险，deadline-期限风险，compliance-合规风险，performance-履约风险，credit-信用风险 */
    private String category;

    /** low-低，medium-中，high-高，extreme-极高（服务端推导，不采信前端） */
    private String level;

    /** 可能性评分 1-5 */
    private Integer probability;

    /** 影响程度评分 1-5 */
    private Integer impact;

    /** 风险值 = probability * impact（服务端计算落库） */
    private BigDecimal riskValue;

    private String description;
    private String response;
    private String status;
    private Long handlerId;
    private String handlerName;
    private LocalDate dueDate;
    private LocalDate resolveDate;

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

    // ==================== 派生字段（不入库） ====================

    /** 类别中文名 */
    @TableField(exist = false)
    private String categoryName;

    /** 等级中文名 */
    @TableField(exist = false)
    private String levelName;

    /** 状态中文名 */
    @TableField(exist = false)
    private String statusName;
}