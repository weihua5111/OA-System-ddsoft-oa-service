package org.flowengine.reservation.application.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.FulfillVO;
import org.flowengine.reservation.api.vo.OrderDetailVO;
import org.flowengine.reservation.api.vo.OrderVO;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderChange;
import org.flowengine.reservation.domain.entity.FeRsvOrderTrace;
import org.flowengine.reservation.domain.entity.FeRsvServiceAttachment;
import org.flowengine.reservation.domain.entity.FeRsvServiceRecord;
import org.flowengine.reservation.domain.entity.FeRsvServiceResult;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.domain.repository.FeRsvFulfillRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderTraceRepository;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.flowengine.reservation.domain.valueobject.ServiceFlowConfig;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 订单出参装配器。
 * 20261007-chenweihua：实体到 VO 的转换与「进度节点 / 可执行动作」的推导集中在这里，
 * 不散到各个 Controller——同一张单在「我的预约」和「工作台」两个入口看到的状态
 * 必须完全一致，分散实现迟早出现一处多算了取消按钮、一处漏算了。
 *
 * <p><b>为什么 actions 由后端推导</b>：能不能受理、能不能改约取决于服务配置与当前状态，
 * 前端若自己判就要把整套配置与规则再实现一遍，两边必然漂移，
 * 表现为「按钮显示了但点了报错」。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderVoAssembler {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 状态码到中文名的兜底映射。
     * 20261007-chenweihua：门户配置里的 statusLabels 才是前台正式文案（可被白标覆盖），
     * 这里是<b>后端兜底</b>——轨迹时间轴在门户配置缺失时也要能显示中文，
     * 否则运营看到的是「assigned」这种给开发看的词。
     * 不放进 OrderStatusEnum 是因为那会改动 P0 冻结的枚举构造签名，
     * 而这份映射只服务于出参展示，属于应用层关注点。
     */
    private static final java.util.Map<String, String> STATUS_LABELS = java.util.Map.ofEntries(
        java.util.Map.entry("draft", "草稿"),
        java.util.Map.entry("submitted", "待受理"),
        java.util.Map.entry("accepted", "待派单"),
        java.util.Map.entry("assigned", "待受约人确认"),
        java.util.Map.entry("provider_confirmed", "待您确认"),
        java.util.Map.entry("confirmed", "预约成功"),
        java.util.Map.entry("pending_service_form", "待填服务信息"),
        java.util.Map.entry("ready", "待服务"),
        java.util.Map.entry("servicing", "服务中"),
        java.util.Map.entry("finished", "待确认结果"),
        java.util.Map.entry("result_confirmed", "待评价"),
        java.util.Map.entry("completed", "已完成"),
        java.util.Map.entry("pending_payment", "待支付"),
        java.util.Map.entry("cancelled", "已取消"),
        java.util.Map.entry("rejected", "已驳回"),
        java.util.Map.entry("noshow", "已爽约"),
        java.util.Map.entry("expired", "已过期"),
        java.util.Map.entry("passed", "已过号"));

    private final FeRsvOrderTraceRepository traceRepository;
    private final FeRsvFulfillRepository fulfillRepository;
    private final FeRsvFormDefRepository formDefRepository;
    // 本模块统一用注入的 ObjectMapper 解析 JSON（与 PortalConfigAssembler / SlaPolicyApplicationService 一致）
    private final ObjectMapper objectMapper;

    /** 申请表单的类型标识，与功能方案 §8.1.10 的 form_type 取值一致 */
    private static final String FORM_TYPE_APPLY = "apply";

    /**
     * 装配列表项。
     *
     * <p><b>约束（20261007-chenweihua）：本方法只允许读 {@code order} 自身的字段。</b>
     * 它被分页循环逐行调用（台账、我的预约、工作台三处），任何一次额外查询都会
     * 直接退化成 N+1——而且退化的方式是「页面从 80ms 变成 3s」，
     * 不会有任何异常或日志，很容易被当成网络问题排查很久。
     *
     * <p>需要关联数据的展示字段（部门名、受约人姓名、支付状态等）请走两个方向之一：
     * 一是订单表上已有的快照列（如 {@code service_name_snapshot}），
     * 二是像 {@code detail()} 那样在单条装配时单独回填。批量回填请新增批量装配入口，
     * 不要在 {@code toVO} 里加查询。
     *
     * @param order 订单
     * @return 列表项
     */
    public OrderVO toVO(FeRsvOrder order) {
        OrderVO vo = new OrderVO();
        fillBase(vo, order);
        return vo;
    }

    /**
     * 装配详情（含进度、轨迹、动作、表单快照与履约信息）。
     *
     * @param order   订单
     * @param profile 服务可约档案，可为空（为空时按「全环节开启」渲染进度，避免节点缺失）
     * @return 详情
     */
    public OrderDetailVO toDetail(FeRsvOrder order, ServiceBookingProfile profile) {
        OrderDetailVO vo = new OrderDetailVO();
        fillBase(vo, order);
        ServiceFlowConfig flow = profile == null ? ServiceFlowConfig.allEnabled() : profile.getFlowConfig();
        vo.setSteps(buildSteps(order, flow));
        vo.setTraces(buildTraces(order));
        vo.setActions(buildActions(order, flow, profile));
        vo.setApplyFormSnapshot(buildFormSnapshot(order, order.getApplyData()));
        vo.setCancelReason(order.getCancelReason());
        vo.setRejectReason(order.getRejectReason());
        vo.setFulfill(buildFulfill(order.getId()));
        return vo;
    }

    // ===== 内部装配 =====

    private void fillBase(OrderVO vo, FeRsvOrder order) {
        vo.setId(str(order.getId()));
        vo.setOrderNo(order.getOrderNo());
        vo.setBizForm(order.getBizForm());
        vo.setServiceId(str(order.getServiceId()));
        vo.setStatus(order.getStatus());
        vo.setServiceName(order.getServiceNameSnapshot());
        vo.setApplicantName(order.getApplicantName());
        vo.setProviderUserName(order.getProviderNameSnapshot());
        vo.setSlotTime(order.getStartTime());
        vo.setEndTime(order.getEndTime());
        vo.setPrio(order.getPriority());
        vo.setSlaFirstResponseAt(order.getSlaFirstResponseDue());
        vo.setSlaResolveAt(order.getSlaResolveDue());
        vo.setCreateTime(order.getCreateTime());
    }

    /**
     * 按九项开关裁剪进度节点。
     * 20261007-chenweihua：关闭的环节必须<b>不出现</b>而不是显示成灰色——
     * 会议室预约的详情页出现「受约人确认（已跳过）」会让用户以为流程卡住了，
     * 而实际上这个服务根本不需要这一步。
     */
    private List<OrderDetailVO.Step> buildSteps(FeRsvOrder order, ServiceFlowConfig flow) {
        List<OrderDetailVO.Step> steps = new ArrayList<>();
        int currentStep = order.getCurrentStep() == null ? 0 : order.getCurrentStep();
        addStep(steps, "apply", "提交申请", 1, currentStep);
        if (flow.isNeedAccept()) {
            addStep(steps, "accept", "受理", 2, currentStep);
        }
        if (flow.isNeedDispatch()) {
            addStep(steps, "dispatch", "派单", 3, currentStep);
        }
        if (flow.isNeedProviderConfirm()) {
            addStep(steps, "provider_confirm", "受约人确认", 4, currentStep);
        }
        if (flow.isNeedApplicantConfirm()) {
            addStep(steps, "applicant_confirm", "申请人确认", 5, currentStep);
        }
        if (flow.isNeedServiceForm()) {
            addStep(steps, "service_form", "填写服务表单", 6, currentStep);
        }
        if (flow.isNeedStart()) {
            addStep(steps, "start", "服务开始", 7, currentStep);
        }
        if (flow.isNeedFinish()) {
            addStep(steps, "finish", "服务结束", 8, currentStep);
        }
        if (flow.isNeedResultConfirm()) {
            addStep(steps, "result_confirm", "结果确认", 9, currentStep);
        }
        if (flow.isNeedReview()) {
            addStep(steps, "review", "服务评价", 10, currentStep);
        }
        return steps;
    }

    private void addStep(List<OrderDetailVO.Step> steps, String key, String label, int stepNo,
                         int currentStep) {
        String status = stepNo < currentStep ? "done" : (stepNo == currentStep ? "current" : "pending");
        steps.add(new OrderDetailVO.Step().setKey(key).setLabel(label).setStatus(status));
    }

    private List<OrderDetailVO.Trace> buildTraces(FeRsvOrder order) {
        List<OrderDetailVO.Trace> result = new ArrayList<>();
        for (FeRsvOrderTrace trace : traceRepository.listTrace(order.getId())) {
            result.add(new OrderDetailVO.Trace()
                .setAction(trace.getAction())
                .setStatusLabel(statusLabel(trace.getToStatus()))
                .setOperator(StringUtils.isNotBlank(trace.getOperatorName())
                    ? trace.getOperatorName() : roleLabel(trace.getOperatorRole()))
                .setTime(trace.getCreateTime() == null ? null : TIME_FORMAT.format(trace.getCreateTime()))
                .setRemark(trace.getReason()));
        }
        return result;
    }

    /**
     * 推导当前可执行动作。
     * 20261007-chenweihua：动作表按状态穷举而不是「按角色过滤」——
     * 同一状态下不同角色能做的事不同（受约人能接单、申请人不能），
     * 用状态做主轴能让「这个状态到底有几种出路」一眼看全，漏一个动作也会被 review 发现。
     */
    private List<OrderDetailVO.Action> buildActions(FeRsvOrder order, ServiceFlowConfig flow,
                                                    ServiceBookingProfile profile) {
        List<OrderDetailVO.Action> actions = new ArrayList<>();
        OrderStatusEnum status = OrderStatusEnum.ofCode(order.getStatus()).orElse(null);
        if (status == null) {
            return actions;
        }
        switch (status) {
            case PENDING_PAYMENT ->
                // 20261007-chenweihua（P4 审计修复）：待支付态缺少出口动作，前端详情页永远收不到
                // 「确认收款/去支付」，订单只能等超时取消。本期为线下收款确认：收费员确认后
                // PayApplicationService.confirm 将状态推进到 SUBMITTED（状态机 PAY 转移）。
                actions.add(action("pay", "确认收款", true));
            case SUBMITTED -> {
                if ("pending".equals(order.getApprovalStatus())) {
                    actions.add(action("approve", "审批通过", true));
                    actions.add(action("reject_approval", "审批驳回", false));
                } else {
                    actions.add(action("accept", "受理", true));
                    actions.add(action("reject", "驳回", false));
                }
            }
            case ACCEPTED -> actions.add(action("dispatch", "派单", true));
            case ASSIGNED -> {
                actions.add(action("provider_confirm", "确认接单", true));
                actions.add(action("provider_reject", "拒单", false));
                actions.add(action("transfer", "转派", false));
            }
            case PROVIDER_CONFIRMED -> actions.add(action("applicant_confirm", "确认预约", true));
            case CONFIRMED, PENDING_SERVICE_FORM ->
                actions.add(action("service_form", "填写服务表单", true));
            case READY -> {
                if (flow.isNeedStart()) {
                    actions.add(action("start", "开始服务", true));
                }
                actions.add(action("checkin", "签到", false));
            }
            case SERVICING -> actions.add(action("finish", "结束服务", true));
            case FINISHED -> actions.add(action("result", "确认结果", true));
            case RESULT_CONFIRMED -> actions.add(action("review", "去评价", true));
            default -> {
                // 终态无动作。重开走管理员独立通道，不在常规动作列表里暴露
            }
        }
        if (profile != null && profile.isAllowReschedule()
            && status.isMainChain()
            && !OrderStatusEnum.DRAFT.equals(status)) {
            actions.add(action("reschedule", "改约", false));
        }
        if (cancellable(status)) {
            actions.add(action("cancel", "取消预约", false));
        }
        return actions;
    }

    private boolean cancellable(OrderStatusEnum status) {
        return switch (status) {
            case DRAFT, SUBMITTED, PENDING_PAYMENT, ACCEPTED, ASSIGNED, PROVIDER_CONFIRMED,
                 CONFIRMED, PENDING_SERVICE_FORM, READY -> true;
            default -> false;
        };
    }

    private OrderDetailVO.Action action(String code, String label, boolean primary) {
        return new OrderDetailVO.Action().setAction(code).setLabel(label).setPrimary(primary);
    }

    /**
     * 解析申请表单快照。
     * 20261007-chenweihua：快照是下单时整份存的 JSON，这里只做「能不能解析」的兜底，
     * 不做结构校验——表单结构随服务配置演进，旧单的结构可能已不被当前模板支持，
     * 校验失败会导致历史单打不开，而历史单恰恰是最需要能打开的那批。
     */
    /**
     * 装配申请表单快照。
     * 20261007-chenweihua：原实现返回 {@code rules: []} + {@code values: {"raw": <整段 JSON>}}，
     * 前端拿不到任何字段值，快照区实际渲染不出来——而「详情页能看到当初填了什么」
     * 是审批与纠纷复盘的主要依据。现在把 apply_data 解析成「字段 → 值」的映射，
     * 并把表单定义里的 form-create rules 一并透传，前端可逐项回填。
     *
     * @param order 订单（含 apply_form_content 快照；为空时回退按 serviceId 现查，兼容存量单）
     * @param json  申请表单数据（apply_data）
     * @return 快照，apply_data 为空时返回 null
     */
    private OrderDetailVO.FormSnapshot buildFormSnapshot(FeRsvOrder order, String json) {
        if (StringUtils.isBlank(json)) {
            return null;
        }
        OrderDetailVO.FormSnapshot snapshot = new OrderDetailVO.FormSnapshot();
        snapshot.setRules(loadFormRules(order));
        snapshot.setValues(parseFormValues(json));
        return snapshot;
    }

    /**
     * 取申请表单的 form-create rules 原文透传。
     * 20261007 深审修复：优先用订单落库的 apply_form_content 快照（判据 6 快照隔离），
     * 存量单无快照时回退按 serviceId 现查；解析失败返回空数组，不影响详情其余部分。
     */
    private List<Object> loadFormRules(FeRsvOrder order) {
        if (StringUtils.isNotBlank(order.getApplyFormContent())) {
            return parseFormRules(order.getApplyFormContent(), order.getId());
        }
        if (order.getServiceId() == null) {
            return List.of();
        }
        try {
            FeRsvFormDef def = formDefRepository.selectByServiceAndType(order.getServiceId(), FORM_TYPE_APPLY);
            if (def == null || StringUtils.isBlank(def.getFormContent())) {
                return List.of();
            }
            return parseFormRules(def.getFormContent(), order.getId());
        } catch (Exception e) {
            log.warn("申请表单规则查询失败 serviceId={} 原因={}", order.getServiceId(), e.getMessage());
            return List.of();
        }
    }

    private List<Object> parseFormRules(String content, Long orderId) {
        try {
            List<Object> rules = objectMapper.readValue(content,
                new TypeReference<List<Object>>() {
                });
            return rules == null ? List.of() : rules;
        } catch (Exception e) {
            log.warn("申请表单规则解析失败 orderId={} 原因={}", orderId, e.getMessage());
            return List.of();
        }
    }

    /**
     * 把 apply_data 解析为字段映射。
     * 解析失败（历史脏数据 / 非本域写入）时退回 {@code {"raw": 原文}}：
     * 详情页至少能显示「当初存的是什么」，而不是整页报错。
     */
    private Map<String, Object> parseFormValues(String json) {
        try {
            Map<String, Object> values = objectMapper.readValue(json,
                new TypeReference<Map<String, Object>>() {
                });
            return values == null ? Map.of("raw", json) : values;
        } catch (Exception e) {
            log.warn("申请表单数据解析失败，按原文返回：{}", e.getMessage());
            return Map.of("raw", json);
        }
    }

    private FulfillVO buildFulfill(Long orderId) {
        FeRsvServiceRecord record = fulfillRepository.selectRecord(orderId);
        FeRsvServiceResult result = fulfillRepository.selectResult(orderId);
        List<FeRsvServiceAttachment> attachments = fulfillRepository.listAttachments(orderId, null);
        if (record == null && result == null && attachments.isEmpty()) {
            return null;
        }
        FulfillVO vo = new FulfillVO();
        if (record != null) {
            vo.setRecordId(str(record.getId()));
            vo.setServiceData(record.getServiceData());
            vo.setActualStartTime(record.getActualStartTime());
            vo.setActualEndTime(record.getActualEndTime());
            vo.setDurationMinutes(record.getDurationMinutes());
            vo.setPlace(record.getPlace());
            vo.setParticipants(record.getParticipants());
            vo.setProcessNote(record.getProcessNote());
            vo.setAbnormalFlag(record.getAbnormalFlag());
            vo.setAbnormalReason(record.getAbnormalReason());
            vo.setRecordStatus(record.getStatus());
        }
        if (result != null) {
            vo.setResultId(str(result.getId()));
            vo.setResultType(result.getResultType());
            vo.setResultSummary(result.getResultSummary());
            vo.setResultDetail(result.getResultDetail());
            vo.setCostAmount(result.getCostAmount());
            vo.setConfirmStatus(result.getConfirmStatus());
            vo.setRejectReason(result.getRejectReason());
        }
        List<FulfillVO.AttachmentVO> attachmentVOs = new ArrayList<>(attachments.size());
        for (FeRsvServiceAttachment attachment : attachments) {
            FulfillVO.AttachmentVO item = new FulfillVO.AttachmentVO();
            item.setId(str(attachment.getId()));
            item.setBizType(attachment.getBizType());
            item.setOssId(str(attachment.getOssId()));
            item.setFileName(attachment.getFileName());
            item.setFileUrl(attachment.getFileUrl());
            item.setFileType(attachment.getFileType());
            item.setFileSize(attachment.getFileSize());
            attachmentVOs.add(item);
        }
        vo.setAttachments(attachmentVOs);
        return vo;
    }

    /**
     * 变更记录转轨迹展示条目。
     * 20261007-chenweihua：改约在轨迹表里只留一条「reschedule」，
     * 详情页要显示「原时间 → 新时间」必须联查变更记录，故单独提供一个转换入口。
     *
     * @param change 变更记录
     * @return 轨迹条目
     */
    public OrderDetailVO.Trace toChangeTrace(FeRsvOrderChange change) {
        String time = change.getNewStartTime() == null ? "" : TIME_FORMAT.format(change.getNewStartTime());
        return new OrderDetailVO.Trace()
            .setAction(change.getChangeType())
            .setStatusLabel(change.getChangeType())
            .setOperator(str(change.getOperatorId()))
            .setTime(time)
            .setRemark(change.getReason());
    }

    /**
     * 装配履约信息（服务记录 + 结果 + 附件）。
     * 20261007-chenweihua：执行页（ExecuteVO）与详情页共用同一份履约数据，
     * 因此把内部装配开一个出口。两边各写一遍的话，迟早出现「详情页看得到附件、
     * 执行页看不到」这种只在某个入口上的缺失，而附件往往是维修/巡检场景唯一的取证。
     *
     * @param orderId 订单主键
     * @return 履约信息，三段皆空时返回 null
     */
    public FulfillVO toFulfill(Long orderId) {
        return buildFulfill(orderId);
    }

    /** 状态码转中文，轨迹与进度节点共用 */
    public String statusLabel(String statusCode) {
        if (statusCode == null) {
            return null;
        }
        return STATUS_LABELS.getOrDefault(statusCode, statusCode);
    }

    /** 角色码转中文 */
    private String roleLabel(String roleCode) {
        if (roleCode == null) {
            return null;
        }
        return switch (roleCode) {
            case "applicant" -> "申请人";
            case "provider" -> "受约人";
            case "dispatcher" -> "派单员";
            case "admin" -> "管理员";
            case "system" -> "系统";
            default -> roleCode;
        };
    }

    /** Long 转 String，null 安全（出参里 ID 一律 String 防雪花精度丢失） */
    private static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }
}
