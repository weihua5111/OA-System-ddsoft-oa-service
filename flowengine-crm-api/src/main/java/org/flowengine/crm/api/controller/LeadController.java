package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.CrmTopCmd;
import org.flowengine.crm.application.cmd.LeadCmd;
import org.flowengine.crm.application.cmd.LeadTransferCmd;
import org.flowengine.crm.application.service.LeadApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.domain.query.LeadQuery;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 销售线索接口（契约 §4.2）。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 */
@Slf4j
@RestController("crmLeadController")
@RequestMapping("/crm/lead")
@RequiredArgsConstructor
public class LeadController {

    private final LeadApplicationService leadService;

    /** 线索分页列表 */
    @SaCheckPermission("crm:lead:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmLead>> page(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            LeadQuery query) {
        PageResult<FeCrmLead> result = leadService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 线索列表（下拉选择用） */
    @SaCheckPermission("crm:lead:list")
    @GetMapping("/list")
    public R<List<FeCrmLead>> list(LeadQuery query) {
        return R.ok(leadService.list(query));
    }

    /** 线索详情 */
    @SaCheckPermission("crm:lead:query")
    @GetMapping("/{id}")
    public R<FeCrmLead> detail(@PathVariable Long id) {
        return R.ok(leadService.detail(id));
    }

    /** 新增线索 */
    @SaCheckPermission("crm:lead:add")
    @PostMapping
    public R<String> create(@RequestBody LeadCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能用 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(leadService.create(cmd)));
    }

    /** 修改线索 */
    @SaCheckPermission("crm:lead:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LeadCmd cmd) {
        leadService.update(cmd);
        return R.ok();
    }

    /** 删除线索 */
    @SaCheckPermission("crm:lead:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        leadService.remove(id);
        return R.ok();
    }

    /** 线索转客户，返回新客户主键 */
    @SaCheckPermission("crm:lead:convert")
    @PostMapping("/{id}/convert")
    public R<String> convert(@PathVariable Long id) {
        return R.ok("操作成功", String.valueOf(leadService.convert(id)));
    }

    /** 领取公共线索 */
    @SaCheckPermission("crm:lead:claim")
    @PostMapping("/{id}/claim")
    public R<Void> claim(@PathVariable Long id) {
        leadService.claim(id);
        return R.ok();
    }

    /** 转移线索归属 */
    @SaCheckPermission("crm:lead:transfer")
    @PostMapping("/{id}/transfer")
    public R<Void> transfer(@PathVariable Long id, @RequestBody LeadTransferCmd cmd) {
        leadService.transfer(id, cmd);
        return R.ok();
    }

    /**
     * 线索操作日志（BP-12）。
     *
     * <p>原型《线索详情》的「操作日志」页签用这个接口。
     * 权限沿用 {@code crm:lead:query} —— 能看线索详情就能看它的日志，
     * 日志里没有比线索详情更多的敏感信息。
     *
     * @param id        线索主键
     * @param pageNum   页码
     * @param pageSize  每页条数
     * @param timeStart 变更时间下界（含，yyyy-MM-dd HH:mm:ss），可空
     * @param timeEnd   变更时间上界（含，yyyy-MM-dd HH:mm:ss），可空
     */
    @SaCheckPermission("crm:lead:query")
    @GetMapping("/{id}/op-log")
    public R<PageResultVO<FeCrmBizChangeLog>> opLog(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime timeStart,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime timeEnd) {
        PageResult<FeCrmBizChangeLog> result = leadService.opLog(id, pageNum, pageSize, timeStart, timeEnd);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /**
     * 置顶 / 取消置顶（BP-14）。
     *
     * <p>20261105-chenweihua：权限位与「编辑资料」同一位（置顶只是列表位置的快捷标记），
     * 数据范围由应用层按各域规则校验。
     */
    @SaCheckPermission("crm:lead:edit")
    @PostMapping("/top")
    public R<Integer> setTop(@RequestBody CrmTopCmd cmd) {
        return R.ok(leadService.setTop(cmd.getIds(), cmd.getTop()));
    }

}
