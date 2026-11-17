package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.dto.PartnerTrainingGateRowDTO;
import org.flowengine.partner.application.dto.PartnerTrainingMetricsDTO;
import org.flowengine.partner.application.service.FePartnerTrainingGateService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 培训闸门与指标接口（契约 05 卷 §5.5：闸门判定在后端 complianceApplies/complianceRiskPartners）。
 *
 * <p>20261116-chenweihua：gate/list 认证门禁总表（每证一行，TableDataInfo 顶层 rows）；
 * metrics 培训域指标卡（R 单对象）。嵌套 /partner/training/gate 两段路径，避开桥接 /partner/training/{id} 通配。
 * 权限段 partner:training:list。</p>
 */
@Slf4j
@RestController("partnerTrainingGateController")
@RequestMapping("/partner/training/gate")
@RequiredArgsConstructor
public class FePartnerTrainingGateController {

    private final FePartnerTrainingGateService gateService;

    @SaCheckPermission("partner:training:list")
    @GetMapping("/list")
    public TableDataInfo<PartnerTrainingGateRowDTO> gateRows() {
        List<PartnerTrainingGateRowDTO> rows = gateService.gateRows();
        return new TableDataInfo<>(rows, rows.size());
    }

    @SaCheckPermission("partner:training:list")
    @GetMapping("/metrics")
    public R<PartnerTrainingMetricsDTO> metrics() {
        return R.ok(gateService.metrics());
    }
}