package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyRuleDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyRuleVO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyVO;
import org.flowengine.oaproject.task.application.service.OaTaskNotifyService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 任务通知Controller（B-P3-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/notify")
@Validated
public class OaTaskNotifyController extends OaTaskBaseController {

    private final OaTaskNotifyService notifyService;

    public OaTaskNotifyController(OaTaskNotifyService notifyService) {
        this.notifyService = notifyService;
    }

    /**
     * 发送单条通知（内部/系统触发用）。
     */
    @PostMapping("/send")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_NOTIFY)
    @SaCheckPermission("task:notify:add")
    public R<Long> send(@RequestBody @Valid OaTaskNotifyCreateDTO dto) {
        return R.ok(notifyService.sendOne(dto));
    }

    /**
     * 批量发送（合并/免打扰/分级/IM同步在此统一处理）。
     */
    @PostMapping("/send-batch")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_NOTIFY)
    @SaCheckPermission("task:notify:add")
    public R<Void> sendBatch(@RequestBody List<OaTaskNotifyCreateDTO> dtos) {
        notifyService.sendBatch(dtos);
        return R.ok();
    }

    /**
     * 分页查询我的通知。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_NOTIFY)
    public R<IPage<OaTaskNotifyVO>> list(@RequestParam(required = false) Integer readFlag,
                                         @RequestParam(required = false) Integer level,
                                         @RequestParam(required = false) String channel,
                                         @RequestParam(defaultValue = "1") long pageNo,
                                         @RequestParam(defaultValue = "20") long pageSize) {
        return R.ok(notifyService.listMy(getCurrentUserId(), pageNo, pageSize, readFlag, level, channel));
    }

    /**
     * 标记已读（notifyId 为空=全部已读）。
     */
    @PutMapping("/read/{notifyId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_NOTIFY)
    @SaCheckPermission("task:notify:edit")
    public R<Void> read(@PathVariable(required = false) Long notifyId) {
        notifyService.markRead(getCurrentUserId(), notifyId);
        return R.ok();
    }

    /**
     * 查询通知规则。
     */
    @GetMapping("/rule/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_NOTIFY)
    public R<List<OaTaskNotifyRuleVO>> listRule() {
        return R.ok(notifyService.listRule(getCurrentUserId()));
    }

    /**
     * 保存通知规则。
     */
    @PostMapping("/rule/save")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_NOTIFY)
    @SaCheckPermission("task:notify:edit")
    public R<Void> saveRule(@RequestBody @Valid OaTaskNotifyRuleDTO dto) {
        notifyService.saveRule(dto, getCurrentUserId());
        return R.ok();
    }

    }