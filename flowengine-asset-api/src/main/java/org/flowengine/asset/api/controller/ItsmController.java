package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.F1OperationDTOs.ChangeRegisterDTO;
import org.flowengine.asset.application.dto.F1OperationDTOs.SlaEscalateDTO;
import org.flowengine.asset.application.dto.ItsCiRelationSaveDTO;
import org.flowengine.asset.application.dto.ItsSlaPolicySaveDTO;
import org.flowengine.asset.application.dto.ItsSlaRecordSaveDTO;
import org.flowengine.asset.application.service.ItsAppService;
import org.flowengine.asset.application.vo.F1OperationVOs.ImpactVO;
import org.flowengine.asset.application.vo.ItsCiRelationVO;
import org.flowengine.asset.application.vo.ItsChangeImpactVO;
import org.flowengine.asset.application.vo.ItsSlaPolicyVO;
import org.flowengine.asset.application.vo.ItsSlaRecordVO;
import org.flowengine.asset.domain.model.query.ItsChangeQuery;
import org.flowengine.asset.domain.model.query.ItsCiRelationQuery;
import org.flowengine.asset.domain.model.query.ItsSlaPolicyQuery;
import org.flowengine.asset.domain.model.query.ItsSlaRecordQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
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

/** ITSM 赛道接口。 */
@SaCheckLogin
@RestController("assetItsmController")
@RequestMapping("/asset/itsm")
@RequiredArgsConstructor
public class ItsmController {

    private final ItsAppService service;

    @SaCheckPermission("asset:itsm:sla:list")
    @GetMapping("/sla/page")
    public R<PageResult<ItsSlaPolicyVO>> slaPage(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "20") int pageSize,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String priority,
                                                @RequestParam(required = false) String status) {
        return R.ok(service.slaPage(AssetContextFactory.current(), pageNum, pageSize,
                new ItsSlaPolicyQuery(keyword, priority, status)));
    }

    @SaCheckPermission("asset:itsm:sla:add")
    @PostMapping("/sla")
    public R<ItsSlaPolicyVO> slaCreate(@RequestBody ItsSlaPolicySaveDTO dto) {
        return R.ok(service.slaCreate(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:itsm:sla:edit")
    @PutMapping("/sla/{id}")
    public R<ItsSlaPolicyVO> slaUpdate(@PathVariable String id, @RequestBody ItsSlaPolicySaveDTO dto) {
        return R.ok(service.slaUpdate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:itsm:sla:remove")
    @DeleteMapping("/sla/{id}")
    public R<Void> slaRemove(@PathVariable String id) {
        service.slaRemove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:itsm:record:list")
    @GetMapping("/sla/record/page")
    public R<PageResult<ItsSlaRecordVO>> slaRecordPage(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "20") int pageSize,
                                                      @RequestParam(required = false) String bizType,
                                                      @RequestParam(required = false) String bizId,
                                                      @RequestParam(required = false) String status) {
        return R.ok(service.slaRecordPage(AssetContextFactory.current(), pageNum, pageSize,
                new ItsSlaRecordQuery(bizType, bizId, status)));
    }

    @SaCheckPermission("asset:itsm:record:add")
    @PostMapping("/sla/record")
    public R<ItsSlaRecordVO> slaRecordStart(@RequestBody ItsSlaRecordSaveDTO dto) {
        return R.ok(service.slaRecordStart(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:itsm:record:escalate")
    @PostMapping("/sla/record/{id}/escalate")
    public R<ItsSlaRecordVO> slaRecordEscalate(@PathVariable String id, @RequestBody(required = false) SlaEscalateDTO dto) {
        return R.ok(service.slaRecordEscalate(AssetContextFactory.current(), id,
                dto == null ? new SlaEscalateDTO(null, null) : dto));
    }

    @SaCheckPermission("asset:itsm:record:list")
    @GetMapping("/sla/alerts")
    public R<List<ItsSlaRecordVO>> slaAlerts() {
        return R.ok(service.slaAlerts(AssetContextFactory.current()));
    }

    @SaCheckPermission("asset:itsm:cmdb:list")
    @GetMapping("/cmdb/relation/page")
    public R<PageResult<ItsCiRelationVO>> cmdbRelationPage(@RequestParam(defaultValue = "1") int pageNum,
                                                          @RequestParam(defaultValue = "20") int pageSize,
                                                          @RequestParam(required = false) String fromAssetId,
                                                          @RequestParam(required = false) String status) {
        return R.ok(service.cmdbRelationPage(AssetContextFactory.current(), pageNum, pageSize,
                new ItsCiRelationQuery(fromAssetId, status)));
    }

    @SaCheckPermission("asset:itsm:cmdb:add")
    @PostMapping("/cmdb/relation")
    public R<ItsCiRelationVO> cmdbRelationAdd(@RequestBody ItsCiRelationSaveDTO dto) {
        return R.ok(service.cmdbRelationAdd(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:itsm:cmdb:remove")
    @DeleteMapping("/cmdb/relation/{id}")
    public R<Void> cmdbRelationRemove(@PathVariable String id) {
        service.cmdbRelationRemove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:itsm:cmdb:list")
    @GetMapping("/cmdb/impact/{assetId}")
    public R<ImpactVO> cmdbImpact(@PathVariable String assetId) {
        return R.ok(service.cmdbImpact(AssetContextFactory.current(), assetId));
    }

    @SaCheckPermission("asset:itsm:change:list")
    @GetMapping("/change/page")
    public R<PageResult<ItsChangeImpactVO>> changePage(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "20") int pageSize,
                                                      @RequestParam(required = false) String assetId,
                                                      @RequestParam(required = false) String impactLevel) {
        return R.ok(service.changePage(AssetContextFactory.current(), pageNum, pageSize,
                new ItsChangeQuery(assetId, impactLevel)));
    }

    @SaCheckPermission("asset:itsm:change:add")
    @PostMapping("/change")
    public R<ItsChangeImpactVO> changeRegister(@RequestBody ChangeRegisterDTO dto) {
        return R.ok(service.changeRegister(AssetContextFactory.current(), dto));
    }
}
