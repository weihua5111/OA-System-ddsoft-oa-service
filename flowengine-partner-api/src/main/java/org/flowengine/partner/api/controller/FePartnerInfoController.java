package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerCmd;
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

/**
 * 伙伴主档接口（契约 01 卷资源 info，00 卷 §2 通用接口形状）。
 * 20261115-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则。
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
}