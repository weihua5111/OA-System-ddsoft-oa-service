package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.cmd.HrAttRequestCmd;
import org.flowengine.hr.application.attendance.query.HrAttRequestQuery;
import org.flowengine.hr.application.attendance.service.AttRequestEffectService;
import org.flowengine.hr.application.attendance.service.HrAttRequestApplicationService;
import org.flowengine.hr.application.attendance.vo.HrAttRequestVo;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 考勤单据接口（B1 考勤假期域资源 attRequest）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:view；create/update/delete→hr:att:request（本人单据 CRUD 走申请码，非管理编辑码）；
 * 动作端点 T5 已建（20261117-chenweihua）：submit→hr:att:request，approve/reject/cancel/effect→hr:att:approve
 * （审批侧特权动作，前端 request.vue onAction/effectDoc R31 同口径）；联动收敛在 AttRequestEffectService 单事务。
 * 模型校验/hours 计算/draft 置态/仅 draft、rejected 可改由应用服务收敛（T3）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrAttRequestController")
@RequestMapping("/hr/attRequest")
@RequiredArgsConstructor
public class HrAttRequestController {

    private final HrAttRequestApplicationService attRequestService;
    private final AttRequestEffectService attRequestEffectService;

    @SaCheckPermission("hr:att:view")
    @GetMapping("/list")
    public TableDataInfo<HrAttRequestVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            HrAttRequestQuery query) {
        PageResult<HrAttRequest> result = attRequestService.page(pageNum, pageSize, query);
        // 20261117-chenweihua B4-T4：VO 承接 createBy/createTime 审计公共列（request.vue createTime 排序消费），照 B2/B3 先例。
        return new TableDataInfo<>(result.getRows().stream().map(HrAttRequestVo::from).toList(), result.getTotal());
    }

    @SaCheckPermission("hr:att:view")
    @GetMapping("/{id}")
    public R<HrAttRequestVo> detail(@PathVariable String id) {
        return R.ok(HrAttRequestVo.from(attRequestService.detail(HrIds.parse(id))));
    }

    @SaCheckPermission("hr:att:request")
    @PostMapping
    public R<String> create(@RequestBody HrAttRequestCmd cmd) {
        return R.ok("操作成功", String.valueOf(attRequestService.create(cmd)));
    }

    @SaCheckPermission("hr:att:request")
    @PutMapping
    public R<Void> update(@RequestBody HrAttRequestCmd cmd) {
        attRequestService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:att:request")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        attRequestService.remove(HrIds.parseList(ids));
        return R.ok();
    }

    /** 提交送审（20261117-chenweihua T5）：draft→pending + 请假冻结（余额不足拒绝，单事务原子） */
    @SaCheckPermission("hr:att:request")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable String id) {
        attRequestEffectService.submit(HrIds.parse(id));
        return R.ok();
    }

    /** 审批通过（T5，B1 直接确认路径；Flowable 挂点见 AttRequestEffectServiceImpl 类头） */
    @SaCheckPermission("hr:att:approve")
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable String id, @RequestParam(required = false) String comment) {
        attRequestEffectService.approve(HrIds.parse(id), comment);
        return R.ok();
    }

    /** 驳回（T5）：pending→rejected + 解冻（账本净额幂等） */
    @SaCheckPermission("hr:att:approve")
    @PostMapping("/{id}/reject")
    public R<Void> reject(@PathVariable String id, @RequestParam(required = false) String comment) {
        attRequestEffectService.reject(HrIds.parse(id), comment);
        return R.ok();
    }

    /** 撤销（T5）：draft/pending/approved/rejected→cancelled + 解冻；权限照需求说明归审批码 */
    @SaCheckPermission("hr:att:approve")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable String id) {
        attRequestEffectService.cancel(HrIds.parse(id));
        return R.ok();
    }

    /** 生效（T5）：approved→effected 五类原子联动；effected 幂等；涉及锁定月报整体拒绝 */
    @SaCheckPermission("hr:att:approve")
    @PostMapping("/{id}/effect")
    public R<Void> effect(@PathVariable String id) {
        attRequestEffectService.effect(HrIds.parse(id));
        return R.ok();
    }

    /**
     * 重新提交（20261117-chenweihua B1-T6）：rejected→draft，照 B0 core resubmit 口径归申请码
     * （非审批特权动作，前端 request.vue R31 resubmit 复核申请权同口径）；再冻结由 submit 承载。
     */
    @SaCheckPermission("hr:att:request")
    @PostMapping("/{id}/resubmit")
    public R<Void> resubmit(@PathVariable String id) {
        attRequestEffectService.resubmit(HrIds.parse(id));
        return R.ok();
    }
}
