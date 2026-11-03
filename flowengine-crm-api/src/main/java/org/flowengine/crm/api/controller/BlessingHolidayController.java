package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmBlessingHolidayVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.BlessingHolidayCmd;
import org.flowengine.crm.application.service.BlessingHolidayApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.BlessingHolidayQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 节假日清单接口（BP-07）。
 *
 * <p>20261102-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmBlessingHolidayController")
@RequestMapping("/crm/blessing-holiday")
@RequiredArgsConstructor
public class BlessingHolidayController {

    private final BlessingHolidayApplicationService holidayService;

    /** 节假日清单分页列表 */
    @SaCheckPermission("crm:blessing-holiday:list")
    @GetMapping("/page")
    public R<PageResultVO<CrmBlessingHolidayVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       BlessingHolidayQuery query) {
        PageResult<CrmBlessingHolidayVO> result = holidayService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 节假日清单列表 */
    @SaCheckPermission("crm:blessing-holiday:list")
    @GetMapping("/list")
    public R<List<CrmBlessingHolidayVO>> list(BlessingHolidayQuery query) {
        return R.ok(holidayService.list(query));
    }

    /** 节假日详情 */
    @SaCheckPermission("crm:blessing-holiday:query")
    @GetMapping("/{id}")
    public R<CrmBlessingHolidayVO> detail(@PathVariable Long id) {
        return R.ok(holidayService.detail(id));
    }

    /** 新增节假日 */
    @SaCheckPermission("crm:blessing-holiday:add")
    @PostMapping
    public R<String> create(@RequestBody BlessingHolidayCmd cmd) {
        return R.ok("操作成功", String.valueOf(holidayService.create(cmd)));
    }

    /** 修改节假日 */
    @SaCheckPermission("crm:blessing-holiday:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody BlessingHolidayCmd cmd) {
        holidayService.update(cmd);
        return R.ok();
    }

    /** 删除节假日 */
    @SaCheckPermission("crm:blessing-holiday:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        holidayService.remove(id);
        return R.ok();
    }
}
