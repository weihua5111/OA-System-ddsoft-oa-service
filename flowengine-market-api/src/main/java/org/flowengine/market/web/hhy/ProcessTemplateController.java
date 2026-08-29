package org.flowengine.market.web.hhy;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.hhy.service.ProcessTemplateService;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.persistence.ProcessTemplatePO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 流程市场Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/hhy/process")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class ProcessTemplateController {

    private final ProcessTemplateService processTemplateService;

    /**
     * 分页查询流程模板列表
     */
    @GetMapping("/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {

        long start = System.currentTimeMillis();
        List<ProcessTemplatePO> list = processTemplateService.findProcessPage(keyword, category, page, pageSize);

        Map<String, Object> result = Map.of(
                "list", list,
                "total", list.size(),
                "page", page,
                "pageSize", pageSize
        );

        log.info("[Performance] ProcessList API, keyword={}, cost={}ms", keyword, System.currentTimeMillis() - start);
        return R.ok(result);
    }

    /**
     * 查询流程模板详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> detail(@PathVariable String id) {
        log.info("[ProcessTemplate] 查询流程模板详情, id={}", id);
        return R.ok(processTemplateService.findProcessDetail(id));
    }

    /**
     * 创建流程模板
     */
    @PostMapping("/create")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> create(@RequestBody ProcessTemplatePO process) {
        log.info("[ProcessTemplate] 创建流程模板, name={}", process.getName());
        String id = processTemplateService.createProcess(process);
        return R.ok(id);
    }

    /**
     * 更新流程模板
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> update(@PathVariable String id, @RequestBody ProcessTemplatePO process) {
        log.info("[ProcessTemplate] 更新流程模板, id={}", id);
        processTemplateService.updateProcess(id, process);
        return R.ok();
    }

    /**
     * 删除流程模板
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> delete(@PathVariable String id) {
        log.info("[ProcessTemplate] 删除流程模板, id={}", id);
        processTemplateService.deleteProcess(id);
        return R.ok();
    }
}
