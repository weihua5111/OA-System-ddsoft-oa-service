package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskRecycleVO;
import org.flowengine.oaproject.task.application.service.OaTaskRecycleService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.web.bind.annotation.*;

/**
 * OA任务回收站Controller（B-P1-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/recycle")
public class OaTaskRecycleController {

    private final OaTaskRecycleService recycleService;

    public OaTaskRecycleController(OaTaskRecycleService recycleService) {
        this.recycleService = recycleService;
    }

    /**
     * 分页查询回收站任务
     */
    @GetMapping("/page")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RECYCLE)
    public R<?> list(@RequestParam(required = false) String keyword,
                     @RequestParam(required = false) Long deptId,
                     @RequestParam(defaultValue = "1") long pageNo,
                     @RequestParam(defaultValue = "20") long pageSize) {
        IPage<OaTaskRecycleVO> page = recycleService.listRecycle(keyword, deptId, pageNo, pageSize);
        return R.ok(page);
    }

    /**
     * 从回收站恢复任务
     */
    @PutMapping("/restore/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RECYCLE)
    @SaCheckPermission("task:recycle:edit")
    public R<?> restore(@PathVariable Long id) {
        recycleService.restore(id);
        return R.ok();
    }

    /**
     * 彻底删除回收站中的任务
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_RECYCLE)
    @SaCheckPermission("task:recycle:remove")
    public R<?> deleteForever(@PathVariable Long id) {
        recycleService.deleteForever(id);
        return R.ok();
    }
}