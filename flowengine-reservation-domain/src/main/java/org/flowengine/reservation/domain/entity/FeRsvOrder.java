package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 预约单（运行域聚合根）。
 * 20261007-chenweihua：一单从生到死的全部事实都挂在本表，是 A3 运行域的心脏。
 *
 * <p><b>为什么大量字段是快照</b>（serviceNameSnapshot / bizForm / applyFormVersion / applyData）：
 * 后台改服务名、改业务形态、改表单模板都是高频操作，若订单只存外键，历史单会「跟着变脸」——
 * 用户三月前约的「A 会议室」今天显示成「B 会议室」，客服无法对账。下单瞬间把当时的
 * 名称、形态、表单版本与整份表单内容拷进本表，存量单永远按当时口径解释。
 *
 * <p><b>version 是流转动用的乐观锁</b>：状态变更一律「status + version 双谓词」条件更新。
 * 两个人同时点「受理」时后到的那个影响行数为 0，必须报错而不是静默覆盖，
 * 否则会出现「我明明驳回了却还是受理了」这种无法复现的问题。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order")
public class FeRsvOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 单号：前缀 + yyyyMMdd + 6 位序列，全局唯一 */
    private String orderNo;

    private Long serviceId;
    private Long sceneId;

    /** 业务形态快照 booking/signup/workorder/repair/onsite */
    private String bizForm;

    private Long portalId;

    /** 报修维修场景关联的资产 */
    private Long assetId;

    /** 周期预约子单指向父单，独立单为 null */
    private Long parentOrderId;

    /** 外部人员主键，applicantType=external 时必填 */
    private Long externalApplicantId;

    private String serviceNameSnapshot;
    private String serviceType;

    // ===== 申请人 =====

    private Long applicantUserId;
    private String applicantName;
    private Long applicantDeptId;
    private String applicantPhone;

    /** employee 内部员工 / external 外部人员 */
    private String applicantType;

    // ===== 受约方 =====

    private Long resourceId;
    private Long assigneeUserId;
    private String providerNameSnapshot;
    private Long providerDeptId;

    // ===== 时段 =====

    private Long slotId;
    private LocalDate slotDate;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    /** 占用份数，团体预约与名额池场景大于 1 */
    private Integer quantity;

    // ===== 状态 =====

    /** 18 态状态码，见 OrderStatusEnum */
    private String status;

    /** 当前步骤号，异常态为 -1 */
    private Integer currentStep;

    /** 优先级 P1-P4，工单/报修 SLA 分档依据 */
    private String priority;

    private String approvalStatus;
    private String approvalOpinion;

    // ===== 表单快照 =====

    private Long applyFormId;
    private Integer applyFormVersion;

    /** 申请表单定义快照（form-create rules JSON 原文），下单时落库，后台改模板不影响存量单 */
    private String applyFormContent;

    /** 申请表单完整内容快照（jsonb 字符串），后台改模板不影响存量单 */
    private String applyData;

    // ===== 派单 =====

    /** none/manual/auto */
    private String dispatchMode;

    /** auto 自动 / manual 人工 / claim 抢单 */
    private String dispatchSource;

    private String dispatchStatus;

    // ===== 支付 =====

    private String payStatus;
    private BigDecimal payAmount;

    // ===== 履约 =====

    private String checkinCode;
    private LocalDateTime checkinTime;
    private LocalDateTime actualStartTime;
    private LocalDateTime actualEndTime;

    // ===== 异常 =====

    private String noshowFlag;
    private String cancelType;
    private String cancelReason;
    private String rejectReason;
    private LocalDateTime cancelTime;
    private Long cancelBy;

    // ===== SLA =====

    private LocalDateTime slaFirstResponseDue;
    private LocalDateTime slaResolveDue;
    private String slaWarned;

    /** 来源 portal 门户 / admin 后台代下单 / api 接口 */
    private String source;

    /** 乐观锁 */
    private Integer version;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
