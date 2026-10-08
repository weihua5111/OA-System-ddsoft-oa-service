package org.flowengine.reservation.api.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 服务运行时配置出参。
 * 20261007-chenweihua：依据功能方案 §4.7 与开发手册 §1.6.1 冻结的字段名，
 * 与前端 {@code src/typings/api/reservation.d.ts} 的 {@code Api.Reservation.ServiceRuntimeConfig} 逐字段对应。
 *
 * <p><b>这个类是「配置驱动」承诺的兑现点，不是普通出参</b>：前台所有页面只允许读这里判断
 * 「要不要显示审批节点」「要不要给评价入口」，严禁页面自己写 {@code if (bizForm === 'workorder')} 这类分支。
 * 一旦前端开始自己判断业务分支，五形态合一会立刻退化成五套代码，后续任何环节调整都要改 N 处。
 *
 * <p>取值来源全部为后台配置（{@code fe_rsv_service} 主体 + {@code fe_rsv_scene} 场景覆盖），
 * 本类只做搬运与结构化，不承载任何业务判定逻辑。
 *
 * <p>ID 一律声明为 {@code String} 而非 {@code Long}：雪花 ID 超出 JS Number 安全整数范围，
 * 用 Long 会被前端 JSON 解析静默截断（末位变 0），且这种错误在页面上表现为「数据查不到」而非报错，极难排查。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "服务运行时配置：前台页面渲染的唯一依据，页面不得自行判断业务分支")
public class ServiceRuntimeConfigVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "服务ID（雪花ID字符串）")
    private String serviceId;

    @Schema(description = "业务形态", allowableValues = {"booking", "signup", "workorder", "repair", "onsite"})
    private String bizForm;

    @Schema(description = "所属门户标识，决定取哪套品牌与文案")
    private String portalKey;

    // ===== 九项环节开关 =====
    // 这九项对应领域层 ServiceFlowConfig 的 need_* 值对象，是状态机短路的配置源。
    // 前台「隐藏不需要的节点」与后端「跳过不需要的流转」必须用同一份开关，
    // 否则会出现「页面没显示审批、订单却卡在待审批」这类前后端不一致的脏单。

    @Schema(description = "是否需要受理环节")
    private Boolean needAccept;

    @Schema(description = "是否需要派单环节")
    private Boolean needDispatch;

    @Schema(description = "是否需要受约人二次确认")
    private Boolean needDoubleConfirm;

    @Schema(description = "是否需要服务过程表单")
    private Boolean needServiceForm;

    @Schema(description = "是否需要开始服务动作")
    private Boolean needStart;

    @Schema(description = "是否需要结束服务动作")
    private Boolean needFinish;

    @Schema(description = "是否需要申请人确认结果")
    private Boolean needResultConfirm;

    @Schema(description = "是否需要评价")
    private Boolean needReview;

    @Schema(description = "是否需要缴费")
    private Boolean needPay;

    // ===== 附加开关 =====

    @Schema(description = "是否走内置轻量审批")
    private Boolean needApproval;

    @Schema(description = "受理通过后是否自动签发凭证（通行码/电子票/服务码）")
    private Boolean autoIssueCredential;

    @Schema(description = "签到方式", allowableValues = {"qrcode", "code", "location", "manual"})
    private String checkinMode;

    @Schema(description = "受约人确认时可否改时间或改人（访客预约场景）")
    private Boolean hostCanModify;

    // ===== 改约规则摘要 =====
    // 这里只给规则摘要供前端展示与前置校验，真正的可改判定在后端，改约一律以后端裁决为准。

    @Schema(description = "是否允许改约")
    private Boolean allowReschedule;

    @Schema(description = "允许改约的字段", allowableValues = {"time", "resource", "content", "quantity"})
    private List<String> rescheduleFields;

    @Schema(description = "改约截止时间（距开始分钟数）")
    private Integer rescheduleDeadlineMin;

    @Schema(description = "改约次数上限")
    private Integer rescheduleLimit;

    // ===== 资源与时段模型 =====

    @Schema(description = "时段模型：间隔/场次/名额池", allowableValues = {"interval", "session", "quota"})
    private String slotMode;

    @Schema(description = "资源类型", allowableValues = {"person", "asset", "virtual"})
    private String resourceType;

    // ===== 表单定义 =====
    // form-create 的 rule 数组，结构由后台表单设计器决定，属开放结构，
    // 用 Object 承接而非定义强类型 DTO——表单字段随业务演进，定义死类型等于给自己埋改不动的债。

    @Schema(description = "申请表单定义（form-create rule 数组）")
    private List<Object> applyForm;

    @Schema(description = "服务过程表单定义（form-create rule 数组）")
    private List<Object> serviceForm;

    @Schema(description = "评价表单定义（form-create rule 数组）")
    private List<Object> reviewForm;

    // ===== 凭证 =====

    @Schema(description = "凭证类型", allowableValues = {"visitor_pass", "registration_ticket", "service_voucher"})
    private String credentialType;

    @Schema(description = "二维码模式：动态刷新防截图盗用 / 内联静态票", allowableValues = {"dynamic", "static_inline"})
    private String qrMode;

    @Schema(description = "动态二维码刷新间隔（秒）")
    private Integer dynamicRefreshSec;

    // ===== SLA（工单/报修/上门）=====

    @Schema(description = "SLA 策略，工单/报修/上门形态才有")
    private Sla sla;

    /**
     * SLA 双时钟策略。
     * 20261007-chenweihua：单独抽成静态内部类而非平铺字段，是因为 SLA 本身是可选块，
     * 平铺会产出一堆恒为 null 的字段，前端每处判断都得先判空再取值。
     */
    @Data
    @Schema(description = "SLA 策略：响应时钟与解决时钟可独立计时")
    public static class Sla implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "时钟模式：双时钟/单时钟", allowableValues = {"dual", "single"})
        private String clockType;

        @Schema(description = "首次响应时限（分钟）")
        private Integer firstResponseMin;

        @Schema(description = "解决时限（分钟）")
        private Integer resolveMin;

        @Schema(description = "优先级编码，与工单优先级规则对应")
        private String prio;
    }

    // ===== 扩展开关 =====

    @Schema(description = "差异开关集合，来自场景与门户的 feature_flags，值类型随开关语义而变故用 Object")
    private Map<String, Object> featureFlags;
}
