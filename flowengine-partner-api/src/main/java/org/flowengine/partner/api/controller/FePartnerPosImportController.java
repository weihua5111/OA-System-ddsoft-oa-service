package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPosImportCmd;
import org.flowengine.partner.application.cmd.PartnerPosImportParseCmd;
import org.flowengine.partner.application.dto.PartnerPosImportResultVO;
import org.flowengine.partner.application.service.FePartnerPosImportService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.domain.query.FePartnerPosImportQuery;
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
 * POS / 动销数据导入接口（契约 04 卷 §4.4 / 附录 A.54：/partner/posImport）。
 *
 * <p>20261116-chenweihua：owner 档。import 动作真解析 CSV（表头 sku,date,qty,amount），
 * 逐行校验错误按物理行号返回 { total, success, errors }；仅支持 .csv（忽略大小写）。
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerPosImportController")
@RequestMapping("/partner/posImport")
@RequiredArgsConstructor
public class FePartnerPosImportController {

    private final FePartnerPosImportService posImportService;

    @SaCheckPermission("partner:pos-import:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPosImport> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerPosImportQuery query) {
        PageResult<FePartnerPosImport> result = posImportService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:pos-import:query")
    @GetMapping("/{id}")
    public R<FePartnerPosImport> detail(@PathVariable String id) {
        return R.ok(posImportService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:pos-import:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPosImportCmd cmd) {
        return R.ok("操作成功", String.valueOf(posImportService.create(cmd)));
    }

    @SaCheckPermission("partner:pos-import:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerPosImportCmd cmd) {
        posImportService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:pos-import:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        posImportService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 契约 §4.4：解析 CSV 内容并回写统计列/状态，出参 { total, success, errors } */
    @SaCheckPermission("partner:pos-import:edit")
    @PostMapping("/import")
    public R<PartnerPosImportResultVO> importCsv(@RequestParam String id,
                                                 @RequestBody PartnerPosImportParseCmd cmd) {
        return R.ok("POS 文件解析完成", posImportService.importCsv(PartnerIds.parse(id), cmd));
    }
}