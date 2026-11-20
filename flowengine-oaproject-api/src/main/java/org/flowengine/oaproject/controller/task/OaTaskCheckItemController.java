package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.*;
import org.flowengine.oaproject.task.application.service.OaTaskCheckItemService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA任务检查清单Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/checklist")
@Validated
public class OaTaskCheckItemController extends OaTaskBaseController {

    private static final Logger log = LoggerFactory.getLogger(OaTaskCheckItemController.class);

    private final OaTaskCheckItemService checkItemService;

    public OaTaskCheckItemController(OaTaskCheckItemService checkItemService) {
        this.checkItemService = checkItemService;
    }

    /**
     * 获取检查清单
     */
    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getCheckList(@PathVariable Long taskId) {
        List<OaTaskCheckItemVO> items = checkItemService.getCheckList(taskId);
        return R.ok(items);
    }

    /**
     * 获取检查进度
     */
    @GetMapping("/progress/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getCheckProgress(@PathVariable Long taskId) {
        var progress = checkItemService.getCheckProgress(taskId);
        return R.ok(progress);
    }

    /**
     * 添加检查项
     */
    @PostMapping("/add")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:check-item:add")
    public R<?> addCheckItem(@RequestBody @Valid OaTaskCheckItemCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();

        Long id = checkItemService.addCheckItem(dto, userId);
        log.info("[Performance] CheckItem added, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新检查项
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:check-item:edit")
    public R<?> updateCheckItem(@PathVariable Long id, @RequestBody OaTaskCheckItemCreateDTO dto) {
        // 20261120：编辑传整个 DTO（标题/子任务/周期/日期/检查人），仅新建人可编辑的校验在服务层
        checkItemService.updateCheckItem(id, dto, getCurrentUserId());
        return R.ok();
    }

    /**
     * 切换检查项状态
     */
    @PutMapping("/toggle/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:check-item:edit")
    public R<?> toggleCheckItem(@PathVariable Long id, @RequestParam boolean isChecked) {
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();
        checkItemService.toggleCheckItem(id, isChecked, userId, userName);
        return R.ok();
    }

    /**
     * 删除检查项
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:check-item:remove")
    public R<?> deleteCheckItem(@PathVariable Long id) {
        checkItemService.deleteCheckItem(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 重新排序
     */
    @PutMapping("/reorder")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:check-item:edit")
    public R<?> reorderCheckItems(@RequestBody List<OaTaskCheckItemCreateDTO> items) {
        checkItemService.reorderCheckItems(items, getCurrentUserId());
        return R.ok();
    }

    /**
     * 批量添加检查项（整批共用一个子任务）
     *
     * <p>20261023-chenweihua：新增必填 subTaskId，与单条新增保持同一条不变式。
     */
    @PostMapping("/batch/add/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:check-item:add")
    public R<?> batchAddCheckItems(@PathVariable Long taskId,
                                   @RequestParam Long subTaskId,
                                   @RequestBody List<String> contents) {
        checkItemService.batchAddCheckItems(taskId, subTaskId, contents, getCurrentUserId());
        return R.ok();
    }

    /**
     * 提交一次定时检查结果（追加记录 + 顺延下次检查日期）
     */
    @PostMapping("/record/add")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:check-item:edit")
    public R<?> addCheckRecord(@RequestBody @Valid OaTaskCheckRecordCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long id = checkItemService.addCheckRecord(dto, getCurrentUserId(), getCurrentUserUserName());
        log.info("[Performance] CheckRecord added, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 查询检查事项的历史检查记录
     */
    @GetMapping("/record/list/{checkItemId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> listCheckRecords(@PathVariable Long checkItemId) {
        return R.ok(checkItemService.listCheckRecords(checkItemId));
    }

    }
