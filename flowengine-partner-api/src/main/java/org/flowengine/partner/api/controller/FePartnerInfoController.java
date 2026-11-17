package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerCmd;
import org.flowengine.partner.application.cmd.PartnerDuplicateCheckCmd;
import org.flowengine.partner.application.cmd.PartnerMergeCmd;
import org.flowengine.partner.application.cmd.PartnerRoleGradeCmd;
import org.flowengine.partner.application.cmd.PartnerStatusCmd;
import org.flowengine.partner.application.dto.Partner360VO;
import org.flowengine.partner.application.dto.PartnerDuplicateCheckVO;
import org.flowengine.partner.application.dto.PartnerHealthRowDTO;
import org.flowengine.partner.application.dto.PartnerStatsVO;
import org.flowengine.partner.application.service.FePartnerInfoService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 伙伴主档接口（契约 01 卷资源 info，00 卷 §2 通用接口形状）。
 * 20261115-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则。
 * 20261116-chenweihua：01 卷尾部 7 个专用端点补齐（360/{id}、stats、status、
 * duplicate-check、merge、role/grade、health）；动作权限用迁移 11 的专用点
 * partner:info:status / :merge / :grade（menu 12005~12007），只读端点复用 list/query。
 *
 * <p><b>list 直接返回 TableDataInfo（顶层 rows）</b>—— 契约三条铁律之一：
 * 禁包 R、禁 data.list。前端桥接 partnerList 按 res.rows 取数。
 *
 * <p>id 路径参数按 String 接收（契约：id 是字符串雪花），PartnerIds 统一转 Long，
 * 非法 id 走业务异常外壳而不是 Spring 的 400 类型转换错误。
 *
 * <p>显式指定 bean 名，避免与其它模块同名类撞名导致启动失败。
 */
@Slf4j
@RestController("partnerInfoController")
@RequestMapping("/partner/info")
@RequiredArgsConstructor
public class FePartnerInfoController {

    private final FePartnerInfoService partnerInfoService;

    /** 伙伴分页列表：顶层 rows，pageSize 上限 500（契约 00 卷 §5） */
    @SaCheckPermission("partner:info:list")
    @GetMapping("/list")
    public TableDataInfo<FePartner> list(@RequestParam(defaultValue = "1") int pageNum,
                                         @RequestParam(defaultValue = "10") int pageSize,
                                         FePartnerQuery query) {
        PageResult<FePartner> result = partnerInfoService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    /** 伙伴详情 */
    @SaCheckPermission("partner:info:query")
    @GetMapping("/{id}")
    public R<FePartner> detail(@PathVariable String id) {
        return R.ok(partnerInfoService.detail(PartnerIds.parse(id)));
    }

    /** 新增伙伴 */
    @SaCheckPermission("partner:info:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能用 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(partnerInfoService.create(cmd)));
    }

    /** 修改伙伴（乐观锁：body 必带 version） */
    @SaCheckPermission("partner:info:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerCmd cmd) {
        partnerInfoService.update(cmd);
        return R.ok();
    }

    /** 批量逻辑删除（id 逗号分隔拼在路径上） */
    @SaCheckPermission("partner:info:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        partnerInfoService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    // ==================== 专用端点（契约 01 卷 §1.2–§1.4） ====================

    /** 360 视图：每表一次 selectByPartnerId 聚合（禁止 N+1），srm/drm/prm 空数组占位 */
    @SaCheckPermission("partner:info:query")
    @GetMapping("/360/{id}")
    public R<Partner360VO> view360(@PathVariable String id) {
        return R.ok(partnerInfoService.view360(PartnerIds.parse(id)));
    }

    /** 统计卡片：total/qualified/pending/expiring/amount，默认 scope=mine 收敛 */
    @SaCheckPermission("partner:info:list")
    @GetMapping("/stats")
    public R<PartnerStatsVO> stats(@RequestParam(required = false) String scope) {
        return R.ok(partnerInfoService.stats(scope));
    }

    /** 状态流转（契约 01 卷 §1.2）：{ id, status, reason, reasonCode? }，状态机 + 流水 + 角色启停 */
    @SaCheckPermission("partner:info:status")
    @PostMapping("/status")
    public R<Void> transitionStatus(@RequestBody PartnerStatusCmd cmd) {
        partnerInfoService.transitionStatus(cmd);
        return R.ok();
    }

    /** 查重（契约 01 卷 §1.2）：{ creditCode?, name? }，全局不收敛，只读检查复用 query 权限 */
    @SaCheckPermission("partner:info:query")
    @PostMapping("/duplicate-check")
    public R<PartnerDuplicateCheckVO> duplicateCheck(@RequestBody PartnerDuplicateCheckCmd cmd) {
        return R.ok(partnerInfoService.duplicateCheck(cmd));
    }

    /** 档案合并（契约 01 卷 §1.2）：{ masterId, mergedIds[], strategy, confirmQualified? } */
    @SaCheckPermission("partner:info:merge")
    @PostMapping("/merge")
    public R<Void> merge(@RequestBody PartnerMergeCmd cmd) {
        partnerInfoService.merge(cmd);
        return R.ok();
    }

    /** 按角色调级（契约 01 卷 §1.3）：{ partnerId, roleType, grade, reason }，写 grade_log + 分级流水 */
    @SaCheckPermission("partner:info:grade")
    @PostMapping("/role/grade")
    public R<Void> adjustRoleGrade(@RequestBody PartnerRoleGradeCmd cmd) {
        partnerInfoService.adjustRoleGrade(cmd);
        return R.ok();
    }

    /** 健康度（契约 01 卷 §1.4）：行以 scope 内 engagementMetric 为键，issues 后端算好返回 */
    @SaCheckPermission("partner:info:list")
    @GetMapping("/health")
    public R<List<PartnerHealthRowDTO>> health(@RequestParam(required = false) String scope) {
        return R.ok(partnerInfoService.health(scope));
    }
}