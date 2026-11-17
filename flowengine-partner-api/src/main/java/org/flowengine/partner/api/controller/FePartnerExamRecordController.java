package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerExamRecordCmd;
import org.flowengine.partner.application.service.FePartnerExamRecordService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.domain.query.FePartnerExamRecordQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 考试记录接口（契约 05 卷 §5.5：/partner/training/exam，list/record 两端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * record 回考试裁决文案（R.okMsg，含通过/未通过 + 剩余机会）。权限段 partner:training:list/add。</p>
 */
@Slf4j
@RestController("partnerExamRecordController")
@RequestMapping("/partner/training/exam")
@RequiredArgsConstructor
public class FePartnerExamRecordController {

    private final FePartnerExamRecordService examService;

    @SaCheckPermission("partner:training:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerExamRecord> list(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   FePartnerExamRecordQuery query) {
        PageResult<FePartnerExamRecord> result = examService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:training:add")
    @PostMapping
    public R<Void> record(@RequestBody PartnerExamRecordCmd cmd) {
        return R.okMsg(examService.record(cmd));
    }
}