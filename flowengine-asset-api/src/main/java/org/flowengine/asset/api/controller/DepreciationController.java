package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.F0OperationDTOs.DepreciationPostDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.VoucherPushDTO;
import org.flowengine.asset.application.service.DepreciationAppService;
import org.flowengine.asset.application.vo.F0OperationVOs.DepPostVO;
import org.flowengine.asset.application.vo.F0OperationVOs.DepPreviewVO;
import org.flowengine.asset.application.vo.DepreciationPeriodVO;
import org.flowengine.asset.application.vo.DepreciationVO;
import org.flowengine.asset.domain.model.query.DepreciationPeriodQuery;
import org.flowengine.asset.domain.model.query.DepreciationQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** F0-2 折旧计提接口（8 端点）。 */
@SaCheckLogin
@RestController("assetDepreciationController")
@RequestMapping("/asset/depreciation")
@RequiredArgsConstructor
public class DepreciationController {

    private final DepreciationAppService service;

    @SaCheckPermission("asset:depreciation:list")
    @GetMapping("/period/page")
    public R<PageResult<DepreciationPeriodVO>> periodPage(@RequestParam(defaultValue = "1") int pageNum,
                                                          @RequestParam(defaultValue = "20") int pageSize,
                                                          @RequestParam(required = false) String keyword,
                                                          @RequestParam(required = false) String status) {
        return R.ok(service.periodPage(AssetContextFactory.current(), pageNum, pageSize, new DepreciationPeriodQuery(keyword, status)));
    }

    @SaCheckPermission("asset:depreciation:add")
    @PostMapping("/period")
    public R<DepreciationPeriodVO> createPeriod(@RequestParam String period,
                                                @RequestParam(required = false) String periodStart,
                                                @RequestParam(required = false) String periodEnd,
                                                @RequestParam(required = false) String remark) {
        return R.ok(service.createPeriod(AssetContextFactory.current(), period, periodStart, periodEnd, remark));
    }

    @SaCheckPermission("asset:depreciation:post")
    @PutMapping("/period/{id}/close")
    public R<DepreciationPeriodVO> closePeriod(@PathVariable String id) {
        return R.ok(service.closePeriod(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:depreciation:list")
    @PostMapping("/preview")
    public R<List<DepPreviewVO>> preview(@RequestBody DepreciationPostDTO dto) {
        return R.ok(service.preview(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:depreciation:post")
    @PostMapping("/post")
    public R<DepPostVO> post(@RequestBody DepreciationPostDTO dto) {
        return R.ok(service.post(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:depreciation:list")
    @GetMapping("/page")
    public R<PageResult<DepreciationVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "20") int pageSize,
                                             @RequestParam(required = false) String period,
                                             @RequestParam(required = false) String postStatus,
                                             @RequestParam(required = false) String assetNo) {
        return R.ok(service.page(AssetContextFactory.current(), pageNum, pageSize, new DepreciationQuery(period, postStatus, assetNo)));
    }

    @SaCheckPermission("asset:depreciation:voucher")
    @GetMapping("/voucher/page")
    public R<PageResult<DepreciationVO>> voucherPage(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "20") int pageSize,
                                                     @RequestParam(required = false) String period) {
        return R.ok(service.page(AssetContextFactory.current(), pageNum, pageSize, new DepreciationQuery(period, "POSTED", null)));
    }

    @SaCheckPermission("asset:depreciation:voucher")
    @PostMapping("/voucher/push")
    public R<Map<String, Object>> pushVoucher(@RequestBody VoucherPushDTO dto) {
        return R.ok(service.buildVoucher(AssetContextFactory.current(), dto));
    }
}
