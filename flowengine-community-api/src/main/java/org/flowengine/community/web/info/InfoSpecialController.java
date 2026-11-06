package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.application.info.dto.InfoSpecialVO;
import org.flowengine.community.application.info.service.InfoSpecialService;
import org.flowengine.community.infrastructure.info.persistence.InfoSpecialPO;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 信息专题接口（专题列表/详情/维护）
 * <p>
 * 专题为门户公开内容（仅展示启用项）；保存/删除支撑管理端维护。
 *
 * @author flowengine
 * @since JDK 25
 */
@RestController
@RequestMapping("/fe/info-c/special")
public class InfoSpecialController {

    private final InfoSpecialService specialService;

    public InfoSpecialController(InfoSpecialService specialService) {
        this.specialService = specialService;
    }

    /**
     * ✅ R2-C 审计 C-20：专题保存/删除/状态切换为管理操作。
     * 模块内无已注册的 info:special:* 权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 专题分页（管理端，含全部状态）
     */
    @GetMapping("/page")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> page(@RequestParam(defaultValue = "1") int pageNo,
                     @RequestParam(defaultValue = "20") int pageSize,
                     @RequestParam(required = false) String status,
                     @RequestParam(required = false) String keyword) {
        return R.ok(specialService.page(pageNo, pageSize, status, keyword));
    }

    /**
     * 门户可见专题列表（启用且展示中）
     */
    @GetMapping("/list")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> list() {
        return R.ok(specialService.listVisible());
    }

    /**
     * 专题详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = "communityCommonLimiter")
    public R<InfoSpecialVO> detail(@PathVariable Long id) {
        return R.ok(specialService.detail(id));
    }

    /**
     * 保存专题（无ID新增，有ID编辑）
     */
    @PostMapping("/save")
    public R<Long> save(@Valid @RequestBody InfoSpecialPO po) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护专题");
        }
        return R.ok(specialService.save(po));
    }

    /**
     * 删除专题
     */
    @PostMapping("/delete/{id}")
    public R<Void> delete(@PathVariable Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除专题");
        }
        specialService.delete(id);
        return R.ok();
    }

    /**
     * 状态切换（启用/停用）
     */
    @PostMapping("/status/{id}")
    public R<Void> status(@PathVariable Long id, @RequestParam(defaultValue = "0") String status) {
        if (!isAdminOperator()) {
            return R.fail("无权限切换专题状态");
        }
        specialService.setStatus(id, status);
        return R.ok();
    }
}