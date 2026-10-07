package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.ExecuteVO;
import org.flowengine.reservation.application.cmd.AttachmentCmd;
import org.flowengine.reservation.application.cmd.ExecuteSubmitCmd;
import org.flowengine.reservation.application.cmd.ResultConfirmCmd;
import org.flowengine.reservation.application.cmd.ResultSubmitCmd;
import org.flowengine.reservation.application.cmd.ReviewSubmitCmd;
import org.flowengine.reservation.application.cmd.ServiceFormCmd;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.application.support.OrderVoAssembler;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderReview;
import org.flowengine.reservation.domain.entity.FeRsvOrderTask;
import org.flowengine.reservation.domain.entity.FeRsvServiceAttachment;
import org.flowengine.reservation.domain.entity.FeRsvServiceRecord;
import org.flowengine.reservation.domain.entity.FeRsvServiceResult;
import org.flowengine.reservation.domain.enums.OperatorRoleEnum;
import org.flowengine.reservation.domain.enums.OrderActionEnum;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.repository.FeRsvCheckinRepository;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.domain.repository.FeRsvFulfillRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderDispatchRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 履约应用服务（P3-14 ~ P3-18）。
 * 20261007-chenweihua：承载「填服务表单 → 开始服务 → 结束服务并录结果 → 申请人确认结果 → 评价」
 * 这条履约链，以及用户点名的履约三表（服务记录 / 服务结果 / 服务附件）的落库。
 *
 * <p><b>为什么三表必须在同一个事务里写</b>：这三张表是「服务到底做成什么样」的完整证据链。
 * 分成三个接口三次提交，任何一次失败都会留下「单子已完成但没有任何服务痕迹」的记录——
 * 而这种缺失在页面上完全看不出来（详情页只显示「暂无」），只在事后审计或纠纷时才暴露，
 * 届时已无法补录。因此执行提交把表单与结果合并成一次请求。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FulfillApplicationService {

    /** 服务附件按业务段归类，与 fe_rsv_service_attachment.biz_type 字典一致 */
    private static final String BIZ_SERVICE = "service";
    private static final String BIZ_RESULT = "result";

    private final FeRsvOrderRepository orderRepository;
    private final FeRsvFulfillRepository fulfillRepository;
    private final FeRsvCheckinRepository checkinRepository;
    private final FeRsvFormDefRepository formDefRepository;
    private final FeRsvOrderDispatchRepository dispatchRepository;
    private final ServiceConfigGateway serviceConfigGateway;
    private final OrderNotifySupport notifySupport;
    private final OrderTransitionSupport transitionSupport;
    private final OrderVoAssembler voAssembler;

    /**
     * 服务执行页数据。
     *
     * @param orderId 订单主键
     * @return 三段表单 schema + 签到态 + 已有履约内容
     */
    public ExecuteVO executeDetail(Long orderId) {
        FeRsvOrder order = requireOrder(orderId);
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        ExecuteVO vo = new ExecuteVO();
        vo.setOrderId(String.valueOf(order.getId()));
        vo.setOrderNo(order.getOrderNo());
        vo.setStatus(order.getStatus());
        vo.setServiceName(order.getServiceNameSnapshot());
        vo.setStartTime(order.getStartTime());
        vo.setEndTime(order.getEndTime());
        vo.setCheckinEnabled(profile.isCheckinEnabled());
        vo.setCheckinMode(profile.getCheckinMode());
        vo.setCheckedIn(checkinRepository.existsSuccess(order.getId()));
        vo.setCheckinTime(order.getCheckinTime());
        vo.setServiceFormRules(formRules(order.getServiceId(), "service"));
        vo.setResultFormRules(formRules(order.getServiceId(), "result"));
        vo.setReviewFormRules(formRules(order.getServiceId(), "review"));
        FeRsvServiceRecord record = fulfillRepository.selectRecord(order.getId());
        vo.setServiceData(record == null ? null : record.getServiceData());
        vo.setFulfill(voAssembler.toFulfill(order.getId()));
        return vo;
    }

    /**
     * 执行提交（服务表单 / 开始 / 结束并录结果）。
     *
     * @param cmd 执行入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void executeSubmit(ExecuteSubmitCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        String action = StringUtils.isNotBlank(cmd.action()) ? cmd.action() : inferAction(status);
        if (action == null) {
            throw new ServiceException("当前状态不支持执行操作，请刷新后查看最新进度");
        }
        switch (action) {
            case "form" -> submitServiceForm(order, profile, cmd.formData(), cmd.attachments());
            case "start" -> startService(order, profile, cmd.attachments());
            case "finish" -> finishService(order, profile, cmd.formData(), cmd.resultData(),
                cmd.attachments());
            default -> throw new ServiceException("未知的执行动作：" + action);
        }
    }

    /**
     * 提交服务记录（功能方案 §9.3 的独立入口，与执行提交等价于 action=form）。
     *
     * @param cmd 服务表单入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void submitRecord(ServiceFormCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        submitServiceForm(order, profile, cmd.serviceData(), cmd.attachments());
    }

    /**
     * 提交服务结果（功能方案 §9.3 的独立入口）。
     *
     * @param cmd 结果入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void submitResult(ResultSubmitCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        if (!OrderStatusEnum.SERVICING.equals(status) && !OrderStatusEnum.FINISHED.equals(status)) {
            throw new ServiceException("服务尚未开始，无法录入服务结果");
        }
        writeResult(order, cmd.resultType(), cmd.resultSummary(), cmd.resultDetail(),
            cmd.costAmount(), cmd.attachments());
        if (OrderStatusEnum.SERVICING.equals(status)) {
            transitionSupport.transit(order, OrderStateMachine.Action.FINISH, profile.getFlowConfig(),
                OrderActionEnum.FINISH, OperatorRoleEnum.PROVIDER, "服务结束");
        }
        closeProviderTasks(order, "result");
        notifySupport.toApplicant(order, "finished", "服务已结束，请确认服务结果：" + order.getOrderNo());
    }

    /**
     * 申请人确认服务结果（驳回则要求受约人重录）。
     *
     * @param cmd 结果确认入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirmResult(ResultConfirmCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        FeRsvServiceResult result = fulfillRepository.selectResult(order.getId());
        if (result == null) {
            throw new ServiceException("该预约还没有服务结果，无法确认");
        }
        boolean accepted = cmd.accepted() == null || Boolean.TRUE.equals(cmd.accepted());
        if (accepted) {
            result.setConfirmStatus("confirmed").setConfirmBy(currentUserId())
                .setConfirmTime(transitionSupport.now());
            fulfillRepository.updateResult(result);
            OrderStatusEnum landed = transitionSupport.transit(order, OrderStateMachine.Action.CONFIRM_RESULT,
                profile.getFlowConfig(), OrderActionEnum.CONFIRM_RESULT, OperatorRoleEnum.APPLICANT,
                "结果确认");
            if (landed == OrderStatusEnum.COMPLETED) {
                notifySupport.toApplicant(order, "completed", "您的服务已完成：" + order.getOrderNo());
            } else {
                notifySupport.toApplicant(order, "result_confirmed", "服务结果已确认，请对本次服务作出评价");
            }
        } else {
            if (StringUtils.isBlank(cmd.rejectReason())) {
                throw new ServiceException("驳回服务结果时必须说明原因");
            }
            result.setConfirmStatus("rejected").setRejectReason(cmd.rejectReason());
            fulfillRepository.updateResult(result);
            transitionSupport.trace(order, OrderActionEnum.CONFIRM_RESULT, OperatorRoleEnum.APPLICANT,
                "结果驳回：" + cmd.rejectReason());
            notifySupport.toApplicant(order, "result_rejected", "服务结果被驳回，请重新提交：" + order.getOrderNo());
        }
    }

    /**
     * 提交评价。
     *
     * @param cmd 评价入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void submitReview(ReviewSubmitCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        if (!OrderStatusEnum.RESULT_CONFIRMED.equals(status)) {
            throw new ServiceException("当前状态不能评价，请先确认服务结果");
        }
        if (cmd.overallScore() == null || cmd.overallScore() < 1 || cmd.overallScore() > 5) {
            throw new ServiceException("请给出 1~5 星的总体评分");
        }
        String targetType = StringUtils.isBlank(cmd.targetType()) ? "service" : cmd.targetType();
        Long targetId = cmd.targetId() == null ? order.getServiceId() : cmd.targetId();
        if (fulfillRepository.selectReview(order.getId(), targetType, targetId) != null) {
            // 一单一评价：允许改评价会把「已评价」变成可以反复刷分，
            // 受约人的评分体系会因此失去意义
            throw new ServiceException("该预约已评价，如需修改请联系管理员");
        }
        FeRsvOrderReview review = new FeRsvOrderReview()
            .setOrderId(order.getId())
            .setEvaluatorId(currentUserId())
            .setTargetType(targetType)
            .setTargetId(targetId)
            .setOverallScore(cmd.overallScore())
            .setScores(cmd.scores())
            .setTags(cmd.tags())
            .setContent(cmd.content())
            .setIsAnonymous(Boolean.TRUE.equals(cmd.anonymous()) ? "1" : "0")
            .setStatus("visible")
            .setDelFlag("0")
            .setCreateBy(currentUserId())
            .setCreateTime(transitionSupport.now());
        fulfillRepository.insertReview(review);
        transitionSupport.transit(order, OrderStateMachine.Action.REVIEW, profile.getFlowConfig(),
            OrderActionEnum.REVIEW, OperatorRoleEnum.APPLICANT, "提交评价");
        notifySupport.toApplicant(order, "reviewed", "感谢您的评价：" + order.getOrderNo());
    }

    // ================================================================== 内部：三段执行

    /** 服务表单：可暂存（draft），提交后若状态在待填阶段则推进到 READY */
    private void submitServiceForm(FeRsvOrder order, ServiceBookingProfile profile, String serviceData,
                                   List<AttachmentCmd> attachments) {
        FeRsvServiceRecord record = fulfillRepository.selectRecord(order.getId());
        boolean submitted = StringUtils.isNotBlank(serviceData);
        if (record == null) {
            FeRsvFormDef def = formDefRepository.selectByServiceAndType(order.getServiceId(), "service");
            record = new FeRsvServiceRecord()
                .setOrderId(order.getId())
                .setServiceFormId(def == null ? null : def.getId())
                .setServiceFormVersion(def == null ? null : def.getVersion())
                .setServiceData(serviceData)
                .setStatus(submitted ? "submitted" : "draft")
                .setOperatorId(currentUserId())
                .setDelFlag("0")
                .setCreateBy(currentUserId())
                .setCreateTime(transitionSupport.now());
            fulfillRepository.insertRecord(record);
        } else {
            record.setServiceData(serviceData)
                .setStatus(submitted ? "submitted" : "draft")
                .setOperatorId(currentUserId());
            fulfillRepository.updateRecord(record);
        }
        saveAttachments(order.getId(), BIZ_SERVICE, record.getId(), attachments);

        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        if (submitted && (OrderStatusEnum.CONFIRMED.equals(status)
            || OrderStatusEnum.PENDING_SERVICE_FORM.equals(status))) {
            transitionSupport.transit(order, OrderStateMachine.Action.SUBMIT_SERVICE_FORM,
                profile.getFlowConfig(), OrderActionEnum.SUBMIT_SERVICE_FORM, OperatorRoleEnum.PROVIDER,
                "提交服务表单");
            notifySupport.toApplicant(order, "service_form_submitted", "服务方已提交服务信息：" + order.getOrderNo());
        }
    }

    private void startService(FeRsvOrder order, ServiceBookingProfile profile,
                              List<AttachmentCmd> attachments) {
        LocalDateTime now = transitionSupport.now();
        order.setActualStartTime(now);
        orderRepository.update(order);
        upsertRecordTimes(order.getId(), now, null);
        saveAttachments(order.getId(), BIZ_SERVICE,
            fulfillRepository.selectRecord(order.getId()) == null
                ? null : fulfillRepository.selectRecord(order.getId()).getId(), attachments);
        transitionSupport.transit(order, OrderStateMachine.Action.START, profile.getFlowConfig(),
            OrderActionEnum.START, OperatorRoleEnum.PROVIDER, "服务开始");
        notifySupport.toApplicant(order, "servicing", "服务已开始：" + order.getOrderNo());
    }

    private void finishService(FeRsvOrder order, ServiceBookingProfile profile, String serviceData,
                               String resultData, List<AttachmentCmd> attachments) {
        LocalDateTime now = transitionSupport.now();
        if (StringUtils.isNotBlank(serviceData)) {
            submitServiceForm(order, profile, serviceData, null);
        }
        order.setActualEndTime(now);
        orderRepository.update(order);
        upsertRecordTimes(order.getId(), null, now);
        writeResult(order, null, null, resultData, null, attachments);
        transitionSupport.transit(order, OrderStateMachine.Action.FINISH, profile.getFlowConfig(),
            OrderActionEnum.FINISH, OperatorRoleEnum.PROVIDER, "服务结束");
        closeProviderTasks(order, "result");
        notifySupport.toApplicant(order, "finished", "服务已结束，请确认服务结果：" + order.getOrderNo());
    }

    /** 写服务结果（存在则更新，避免重复提交产生两条结果让申请人不知道确认哪条） */
    private void writeResult(FeRsvOrder order, String resultType, String resultSummary,
                             String resultDetail, BigDecimal costAmount,
                             List<AttachmentCmd> attachments) {
        FeRsvServiceRecord record = fulfillRepository.selectRecord(order.getId());
        Integer duration = null;
        if (record != null && record.getActualStartTime() != null) {
            LocalDateTime end = record.getActualEndTime() == null
                ? transitionSupport.now() : record.getActualEndTime();
            duration = (int) Math.max(Duration.between(record.getActualStartTime(), end).toMinutes(), 0);
        }
        FeRsvServiceResult existing = fulfillRepository.selectResult(order.getId());
        if (existing == null) {
            existing = new FeRsvServiceResult()
                .setOrderId(order.getId())
                .setResultType(StringUtils.isBlank(resultType) ? "completed" : resultType)
                .setResultSummary(resultSummary)
                .setResultDetail(resultDetail)
                .setCostAmount(costAmount)
                .setDurationMinutes(duration)
                .setConfirmStatus("pending")
                .setDelFlag("0")
                .setCreateBy(currentUserId())
                .setCreateTime(transitionSupport.now());
            fulfillRepository.insertResult(existing);
        } else {
            if (StringUtils.isNotBlank(resultType)) {
                existing.setResultType(resultType);
            }
            existing.setResultSummary(resultSummary)
                .setResultDetail(resultDetail)
                .setCostAmount(costAmount)
                .setDurationMinutes(duration)
                // 重录结果后必须回到待确认：否则上一次的「已确认」会覆盖这一次的新内容
                .setConfirmStatus("pending")
                .setRejectReason(null);
            fulfillRepository.updateResult(existing);
        }
        saveAttachments(order.getId(), BIZ_RESULT, existing.getId(), attachments);
    }

    private void upsertRecordTimes(Long orderId, LocalDateTime start, LocalDateTime end) {
        FeRsvServiceRecord record = fulfillRepository.selectRecord(orderId);
        if (record == null) {
            record = new FeRsvServiceRecord()
                .setOrderId(orderId)
                .setStatus("draft")
                .setOperatorId(currentUserId())
                .setDelFlag("0")
                .setCreateBy(currentUserId())
                .setCreateTime(transitionSupport.now());
        }
        if (start != null) {
            record.setActualStartTime(start);
        }
        if (end != null) {
            record.setActualEndTime(end);
        }
        if (record.getActualStartTime() != null && record.getActualEndTime() != null) {
            record.setDurationMinutes((int) Math.max(Duration.between(record.getActualStartTime(),
                record.getActualEndTime()).toMinutes(), 0));
        }
        if (record.getId() == null) {
            fulfillRepository.insertRecord(record);
        } else {
            fulfillRepository.updateRecord(record);
        }
    }

    private void saveAttachments(Long orderId, String bizType, Long bizId,
                                 List<AttachmentCmd> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        List<FeRsvServiceAttachment> rows = new ArrayList<>(attachments.size());
        for (AttachmentCmd item : attachments) {
            if (item == null) {
                continue;
            }
            rows.add(new FeRsvServiceAttachment()
                .setOrderId(orderId)
                .setBizType(bizType)
                .setBizId(bizId)
                .setOssId(item.ossId())
                .setFileName(item.fileName())
                .setFileUrl(item.fileUrl())
                .setFileType(item.fileType())
                .setFileSize(item.fileSize())
                .setUploadBy(currentUserId())
                .setDelFlag("0")
                .setCreateBy(currentUserId())
                .setCreateTime(transitionSupport.now()));
        }
        fulfillRepository.insertAttachments(rows);
    }

    /** 关掉该单上未完成的受约人待办：服务做完了还挂着待办，受约人会反复被提醒 */
    private void closeProviderTasks(FeRsvOrder order, String handleResult) {
        // 20261007-chenweihua：改为按 orderId 直查。原实现拉该受约人名下全部 pending 待办
        // 再在内存里按 orderId 过滤——受约人手上单越多，为找 1 条拉回的垃圾行越多
        List<FeRsvOrderTask> tasks = dispatchRepository.listTaskByOrder(order.getId(),
            List.of("pending"));
        for (FeRsvOrderTask task : tasks) {
            task.setStatus("done").setHandleTime(transitionSupport.now())
                .setHandleResult(handleResult);
            dispatchRepository.updateTask(task);
        }
    }

    private String inferAction(OrderStatusEnum status) {
        return switch (status) {
            case CONFIRMED, PENDING_SERVICE_FORM -> "form";
            case READY -> "start";
            case SERVICING -> "finish";
            default -> null;
        };
    }

    private List<Object> formRules(Long serviceId, String formType) {
        FeRsvFormDef def = formDefRepository.selectByServiceAndType(serviceId, formType);
        if (def == null || StringUtils.isBlank(def.getFormContent())) {
            return List.of();
        }
        // 表单内容原样透出：前端用 form-create 渲染，结构由可视化设计器决定，
        // 后端反序列化再序列化一次只会引入「字段顺序变化」这种无意义的 diff
        return List.of(def.getFormContent());
    }

    private FeRsvOrder requireOrder(Long id) {
        if (id == null) {
            throw new ServiceException("订单ID不能为空");
        }
        FeRsvOrder order = orderRepository.selectById(id);
        if (order == null) {
            throw new ServiceException("预约单不存在或已被删除");
        }
        return order;
    }

    private ServiceBookingProfile requireProfile(Long serviceId) {
        ServiceBookingProfile profile = serviceConfigGateway.load(serviceId);
        if (profile == null) {
            throw new ServiceException("服务不存在或已下线，无法继续操作");
        }
        return profile;
    }

    private Long currentUserId() {
        try {
            return org.flowengine.common.satoken.utils.LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
