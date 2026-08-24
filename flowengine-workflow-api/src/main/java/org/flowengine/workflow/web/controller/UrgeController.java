package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.UrgeRequest;
import org.flowengine.workflow.application.workflow.dto.UrgeResult;
import org.flowengine.workflow.application.workflow.dto.UrgeSingleRequest;
import org.flowengine.workflow.application.workflow.service.UrgeApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.vo.UrgeRecordVO;
import org.flowengine.workflow.web.dto.UrgeInstanceRequest;
import org.flowengine.workflow.web.dto.UrgeInstanceResponse;
import org.flowengine.workflow.web.dto.UrgeSingleUserRequest;
import org.flowengine.workflow.web.dto.UrgeSingleUserResponse;
import org.flowengine.workflow.web.vo.UrgeHistoryVO;
import org.flowengine.workflow.web.vo.UrgeStatusVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 催办控制器 - 提供催办相关接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/urge")
@Tag(name = "催办管理", description = "催办相关接口")
public class UrgeController {

    private final UrgeApplicationService urgeApplicationService;

    /**
     * 催办全部待办人员 - 兼容旧接口process/workFlowInstUrge
     */
    @PostMapping("/all")
    @Operation(summary = "催办全部待办人员", description = "催办流程实例当前节点的所有待办人员")
    public R<UrgeResult> urgeAllUsers(
            @Validated @RequestBody UrgeRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Name", required = false) String userName) {

        String urgeUserId = getCurrentUserId(userId);
        String urgeUserName = getCurrentUserName(userName);

        log.info("催办全部待办人员请求: instId={}, urgeUserId={}", request.getInstId(), urgeUserId);

        UrgeResult result = urgeApplicationService.urgeAllUsers(request, urgeUserId, urgeUserName);
        return R.ok(result);
    }

    /**
     * 催办流程 - RESTful风格接口
     * 催办当前步骤所有待办人
     *
     * POST /workflow/instance/{instanceId}/urge
     */
    @PostMapping("/instance/{instanceId}/urge")
    @Operation(summary = "催办流程", description = "催办流程实例当前步骤所有待办人")
    public R<UrgeInstanceResponse> urgeInstance(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId,
            @Validated @RequestBody UrgeInstanceRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Name", required = false) String userName) {

        String urgeUserId = getCurrentUserId(request.userId() != null ? request.userId() : userId);
        String urgeUserName = getCurrentUserName(userName);

        log.info("催办流程请求: instanceId={}, urgeUserId={}", instanceId, urgeUserId);

        UrgeRequest urgeRequest = new UrgeRequest();
        urgeRequest.setInstId(instanceId);
        urgeRequest.setRemark(request.remark());

        UrgeResult result = urgeApplicationService.urgeAllUsers(urgeRequest, urgeUserId, urgeUserName);

        if (result.isSuccess() && result.getSuccessCount() > 0) {
            List<UrgeInstanceResponse.NotifiedUser> notifiedUsers = result.getDetails().stream()
                    .map(d -> new UrgeInstanceResponse.NotifiedUser(d.getTargetUserId(), d.getTargetUserName()))
                    .toList();
            return R.ok(UrgeInstanceResponse.success(result.getSuccessCount(), LocalDateTime.now(), notifiedUsers));
        } else {
            return R.ok(UrgeInstanceResponse.fail(result.getMessage()));
        }
    }

    /**
     * 单用户催办 - RESTful风格接口
     * 催办指定经办人
     *
     * POST /workflow/instance/{instanceId}/urge/single
     */
    @PostMapping("/instance/{instanceId}/urge/single")
    @Operation(summary = "单用户催办", description = "催办指定经办人")
    public R<UrgeSingleUserResponse> urgeSingleUserInstance(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId,
            @Validated @RequestBody UrgeSingleUserRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Name", required = false) String userName) {

        String urgeUserId = getCurrentUserId(request.userId() != null ? request.userId() : userId);
        String urgeUserName = getCurrentUserName(userName);

        log.info("单用户催办请求: instanceId={}, targetUserId={}, urgeUserId={}",
                instanceId, request.targetUserId(), urgeUserId);

        UrgeSingleRequest singleRequest = new UrgeSingleRequest();
        singleRequest.setInstId(instanceId);
        singleRequest.setTargetUserId(request.targetUserId());
        singleRequest.setRemark(request.remark());

        UrgeResult result = urgeApplicationService.urgeSingleUser(singleRequest, urgeUserId, urgeUserName);

        if (result.isSuccess() && result.getSuccessCount() > 0) {
            return R.ok(UrgeSingleUserResponse.success(LocalDateTime.now()));
        } else {
            return R.ok(UrgeSingleUserResponse.skipped(result.getMessage()));
        }
    }

    /**
     * 获取催办历史 - RESTful风格接口
     *
     * GET /workflow/instance/{instanceId}/urge/history
     */
    @GetMapping("/instance/{instanceId}/urge/history")
    @Operation(summary = "获取催办历史", description = "获取流程实例的催办历史记录")
    public R<List<UrgeHistoryVO>> getUrgeHistory(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId) {
        log.info("获取催办历史: instanceId={}", instanceId);

        List<UrgeApplicationService.UrgeHistoryResult> historyResults =
                urgeApplicationService.getUrgeHistory(instanceId);

        List<UrgeHistoryVO> historyVOList = historyResults.stream()
                .map(h -> new UrgeHistoryVO(
                        null,
                        h.fromUserId(),
                        h.fromUserName(),
                        h.toUserId(),
                        h.toUserName(),
                        null,
                        null,
                        h.lastUrgeTime(),
                        null,
                        null,
                        null
                ))
                .toList();

        return R.ok(historyVOList);
    }

    /**
     * 获取催办状态 - RESTful风格接口
     *
     * GET /workflow/instance/{instanceId}/urge/status
     */
    @GetMapping("/instance/{instanceId}/urge/status")
    @Operation(summary = "获取催办状态", description = "获取流程实例的催办状态")
    public R<UrgeStatusVO> getUrgeStatus(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        String currentUserId = getCurrentUserId(userId);
        log.info("获取催办状态: instanceId={}, userId={}", instanceId, currentUserId);

        UrgeApplicationService.UrgeStatusResult statusResult =
                urgeApplicationService.getUrgeStatus(instanceId, currentUserId);

        if (statusResult.canUrge()) {
            return R.ok(UrgeStatusVO.of(
                    statusResult.lastUrgeTime(),
                    statusResult.totalUrgeCount(),
                    true
            ));
        } else {
            return R.ok(UrgeStatusVO.notAllowed(
                    statusResult.lastUrgeTime(),
                    statusResult.totalUrgeCount(),
                    statusResult.nextUrgeTime(),
                    "催办频率限制，请在60分钟后重试"
            ));
        }
    }

    /**
     * 单独催办一人 - 兼容旧接口process/workFlowInstSingleUserUrge
     */
    @PostMapping("/single")
    @Operation(summary = "单独催办一人", description = "针对特定一个人发送催办通知")
    public R<UrgeResult> urgeSingleUser(
            @Validated @RequestBody UrgeSingleRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Name", required = false) String userName) {

        String urgeUserId = getCurrentUserId(userId);
        String urgeUserName = getCurrentUserName(userName);

        log.info("单独催办请求: instId={}, targetUserId={}, urgeUserId={}",
                request.getInstId(), request.getTargetUserId(), urgeUserId);

        UrgeResult result = urgeApplicationService.urgeSingleUser(request, urgeUserId, urgeUserName);
        return R.ok(result);
    }

    /**
     * 获取流程实例的催办记录
     */
    @GetMapping("/records/{instId}")
    @Operation(summary = "获取催办记录", description = "获取指定流程实例的所有催办记录")
    public R<List<UrgeRecordVO>> getUrgeRecords(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        log.info("获取催办记录: instId={}", instId);
        List<UrgeRecordVO> records = urgeApplicationService.getUrgeRecords(instId);
        return R.ok(records);
    }

    /**
     * 获取最新催办记录
     */
    @GetMapping("/records/{instId}/recent")
    @Operation(summary = "获取最新催办记录", description = "获取指定流程实例的最新催办记录")
    public R<List<UrgeRecordVO>> getRecentUrgeRecords(
            @Parameter(description = "流程实例ID") @PathVariable String instId,
            @Parameter(description = "返回记录数量") @RequestParam(defaultValue = "10") int limit) {
        log.info("获取最新催办记录: instId={}, limit={}", instId, limit);
        List<UrgeRecordVO> records = urgeApplicationService.getRecentUrgeRecords(instId, limit);
        return R.ok(records);
    }

    /**
     * 获取当前用户ID
     */
    private String getCurrentUserId(String userId) {
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "admin";
        }
    }

    /**
     * 获取当前用户名
     */
    private String getCurrentUserName(String userName) {
        if (userName != null && !userName.isBlank()) {
            return userName;
        }
        // 对齐说明：在未透传用户名请求头时，回退到登录ID，避免返回空用户名导致催办记录不可追踪。
        return getCurrentUserId(null);
    }
}