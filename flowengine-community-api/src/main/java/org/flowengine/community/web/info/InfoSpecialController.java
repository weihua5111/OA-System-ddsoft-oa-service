package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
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
     * 专题分页（管理端，含全部状态）
     */
    @GetMapping("/page")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> page(@RequestParam(defaultValue = "1") int pageNo,
                     @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(specialService.page(pageNo, pageSize));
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
        return R.ok(specialService.save(po));
    }

    /**
     * 删除专题
     */
    @PostMapping("/delete/{id}")
    public R<Void> delete(@PathVariable Long id) {
        specialService.delete(id);
        return R.ok();
    }

    /**
     * 状态切换（启用/停用）
     */
    @PostMapping("/status/{id}")
    public R<Void> status(@PathVariable Long id, @RequestParam(defaultValue = "0") String status) {
        specialService.setStatus(id, status);
        return R.ok();
    }
}