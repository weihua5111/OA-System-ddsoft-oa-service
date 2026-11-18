package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrTransferCmd;
import org.flowengine.hr.application.core.query.HrTransferQuery;
import org.flowengine.hr.application.core.service.HrDocActionService;
import org.flowengine.hr.application.core.service.HrTransferApplicationService;
import org.flowengine.hr.application.core.service.TransferEffectService;
import org.flowengine.hr.application.core.vo.HrTransferVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTransfer;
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
 * 异动单接口（B0 核心域资源 transfer）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:transfer:create；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 * T6 补生效端点（perms.ts 未设独立 effect 码，域内 create 码即写边界，与前端 canEffect 同码）
 * 与状态标记端点（approve/reject 复核 hr:core:approve，其余动作域内 create 码）。
 */
@Slf4j
@RestController("hrTransferController")
@RequestMapping("/hr/transfer")
@RequiredArgsConstructor
public class HrTransferController {

    private final HrTransferApplicationService transferService;
    private final TransferEffectService transferEffectService;
    private final HrDocActionService docActionService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrTransferVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize,
                                          HrTransferQuery query) {
        PageResult<HrTransfer> result = transferService.page(pageNum, pageSize, query);
        // 20261117-chenweihua B4-T4：VO 承接 createBy/createTime 审计公共列 + before/after 快照（实体 @JsonIgnore），照 B2/B3 先例。
        return new TableDataInfo<>(result.getRows().stream().map(HrTransferVo::from).toList(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrTransferVo> detail(@PathVariable String id) {
        return R.ok(HrTransferVo.from(transferService.detail(HrIds.parse(id))));
    }

    @SaCheckPermission("hr:core:transfer:create")
    @PostMapping
    public R<String> create(@RequestBody HrTransferCmd cmd) {
        return R.ok("操作成功", String.valueOf(transferService.create(cmd)));
    }

    @SaCheckPermission("hr:core:transfer:create")
    @PutMapping
    public R<Void> update(@RequestBody HrTransferCmd cmd) {
        transferService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:transfer:create")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        transferService.remove(HrIds.parseList(ids));
        return R.ok();
    }

    /** 异动生效（部门/主岗位/职级/调薪/留痕/回写，单事务幂等） */
    @SaCheckPermission("hr:core:transfer:create")
    @PostMapping("/{id}/effect")
    public R<Void> effect(@PathVariable String id) {
        transferEffectService.effect(HrIds.parse(id));
        return R.ok();
    }

    /** 单据状态标记（B0 直接生效路径；R31 写入口顶部独立复核权限） */
    @PostMapping("/{id}/action")
    public R<Void> action(@PathVariable String id,
                          @RequestParam String action,
                          @RequestParam(required = false) String comment) {
        if ("approve".equals(action) || "reject".equals(action)) {
            StpUtil.checkPermission("hr:core:approve");
        } else {
            StpUtil.checkPermission("hr:core:transfer:create");
        }
        docActionService.apply("transfer", HrIds.parse(id), action, comment);
        return R.ok();
    }
}
