package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.application.service.RecurringTemplateApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvRecurringTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 周期预约模板接口（管理端）。
 * 20261007-chenweihua：P2-25。
 *
 * <p>本 Controller 只提供查询与预览，<b>不提供新增/编辑/删除</b>：
 * 周期模板的建单语义（申请人、跳过冲突、基准时段规则）与运行域的提交入口重叠，
 * 两处各开一个写入口迟早会有一处漏校验。按既定分工，模板的写入口归运行域。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/recurring-template")
@RequiredArgsConstructor
public class RecurringTemplateController {

    private final RecurringTemplateApplicationService templateService;

    /** 某服务下的模板列表（含停用），供管理页展示 */
    @SaCheckPermission("reservation:config:recurring:list")
    @GetMapping("/list")
    public R<List<FeRsvRecurringTemplate>> list(@RequestParam(required = false) Long serviceId) {
        return R.ok(templateService.listByServiceId(serviceId));
    }

    /**
     * 预览展开结果：把模板在指定区间内会生成哪些期次直接算给管理页看。
     *
     * <p>没有这个接口的话，用户只能建完模板等一周才知道配对不对；
     * 而周期配错（星期填错、次数填成循环天数）恰恰要等一段时间才暴露。
     */
    @SaCheckPermission("reservation:config:recurring:list")
    @GetMapping("/{id}/expand")
    public R<List<LocalDate>> expand(@PathVariable Long id,
                                     @RequestParam(required = false) LocalDate from,
                                     @RequestParam(required = false) LocalDate to) {
        FeRsvRecurringTemplate template = templateService.getById(id);
        if (template == null) {
            return R.fail("周期模板不存在或已删除");
        }
        return R.ok(templateService.expand(template, from, to));
    }

    /**
     * 预览下一次生成的日期。
     *
     * <p>比 {@code /expand} 更常用：用户配完模板最想确认的是「下一次会是什么时候来」，
     * 展开整个区间反而信息过载。
     */
    @SaCheckPermission("reservation:config:recurring:list")
    @GetMapping("/{id}/next")
    public R<LocalDate> next(@PathVariable Long id) {
        FeRsvRecurringTemplate template = templateService.getById(id);
        if (template == null) {
            return R.fail("周期模板不存在或已删除");
        }
        List<LocalDate> upcoming = templateService.expand(template, LocalDate.now(), null);
        return R.ok(upcoming.isEmpty() ? null : upcoming.get(0));
    }
}
