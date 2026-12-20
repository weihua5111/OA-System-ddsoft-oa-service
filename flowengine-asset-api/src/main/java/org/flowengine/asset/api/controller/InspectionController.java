package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.F0OperationDTOs.AbnormalToWoDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.GenTaskDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.InspectionPlanDTO;
import org.flowengine.asset.application.dto.InspectionRecordSaveDTO;
import org.flowengine.asset.application.service.InspectionAppService;
import org.flowengine.asset.application.vo.InspectionPlanVO;
import org.flowengine.asset.application.vo.InspectionRecordVO;
import org.flowengine.asset.application.vo.InspectionTaskVO;
import org.flowengine.asset.domain.model.query.InspectionPlanQuery;
import org.flowengine.asset.domain.model.query.InspectionRecordQuery;
import org.flowengine.asset.domain.model.query.InspectionTaskQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F0-4 点检核验接口。 */
@SaCheckLogin
@RestController("assetInspectionController")
@RequestMapping("/asset/inspection")
@RequiredArgsConstructor
public class InspectionController {

    private final InspectionAppService service;

    @SaCheckPermission("asset:inspection:list")
    @GetMapping("/plan/page")
    public R<PageResult<InspectionPlanVO>> planPage(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "20") int pageSize,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String status) {
        return R.ok(service.planPage(AssetContextFactory.current(), pageNum, pageSize, new InspectionPlanQuery(keyword, status)));
    }

    @SaCheckPermission("asset:inspection:add")
    @PostMapping("/plan")
    public R<InspectionPlanVO> createPlan(@RequestBody InspectionPlanDTO dto) {
        return R.ok(service.createPlan(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:inspection:edit")
    @PostMapping("/plan/generate-tasks")
    public R<Integer> generateTasks(@RequestBody GenTaskDTO dto) {
        return R.ok(service.generateTasks(AssetContextFactory.current(), dto.planId()));
    }

    @SaCheckPermission("asset:inspection:list")
    @GetMapping("/task/page")
    public R<PageResult<InspectionTaskVO>> taskPage(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "20") int pageSize,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String assigneeId,
                                                    @RequestParam(required = false) String planId) {
        return R.ok(service.taskPage(AssetContextFactory.current(), pageNum, pageSize,
                new InspectionTaskQuery(keyword, status,
                        org.flowengine.asset.application.service.AssetIds.parseOptional(assigneeId),
                        org.flowengine.asset.application.service.AssetIds.parseOptional(planId))));
    }

    @SaCheckPermission("asset:inspection:execute")
    @PostMapping("/record")
    public R<InspectionRecordVO> record(@RequestBody InspectionRecordSaveDTO dto) {
        return R.ok(service.record(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:inspection:execute")
    @PostMapping("/abnormal-to-wo")
    public R<InspectionRecordVO> abnormalToWo(@RequestBody AbnormalToWoDTO dto) {
        return R.ok(service.abnormalToWo(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:inspection:list")
    @GetMapping("/record/page")
    public R<PageResult<InspectionRecordVO>> recordPage(@RequestParam(defaultValue = "1") int pageNum,
                                                        @RequestParam(defaultValue = "20") int pageSize,
                                                        @RequestParam(required = false) String taskId,
                                                        @RequestParam(required = false) String result,
                                                        @RequestParam(required = false) String keyword) {
        return R.ok(service.recordPage(AssetContextFactory.current(), pageNum, pageSize,
                new InspectionRecordQuery(org.flowengine.asset.application.service.AssetIds.parseOptional(taskId), result, keyword)));
    }
}
