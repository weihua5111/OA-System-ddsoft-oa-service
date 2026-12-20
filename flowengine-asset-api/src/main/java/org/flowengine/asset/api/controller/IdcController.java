package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.F1OperationDTOs.TopoEdgeDTO;
import org.flowengine.asset.application.dto.F1OperationDTOs.TopoNodeDTO;
import org.flowengine.asset.application.dto.IdcCableSaveDTO;
import org.flowengine.asset.application.dto.IdcIpAddrSaveDTO;
import org.flowengine.asset.application.dto.IdcIpSubnetSaveDTO;
import org.flowengine.asset.application.dto.IdcPortSaveDTO;
import org.flowengine.asset.application.dto.IdcRackSaveDTO;
import org.flowengine.asset.application.dto.IdcRackUnitSaveDTO;
import org.flowengine.asset.application.service.IdcAppService;
import org.flowengine.asset.application.vo.F1OperationVOs.TopoDataVO;
import org.flowengine.asset.application.vo.IdcCableVO;
import org.flowengine.asset.application.vo.IdcIpAddrVO;
import org.flowengine.asset.application.vo.IdcIpSubnetVO;
import org.flowengine.asset.application.vo.IdcPortVO;
import org.flowengine.asset.application.vo.IdcRackUnitVO;
import org.flowengine.asset.application.vo.IdcRackVO;
import org.flowengine.asset.application.vo.IdcTopoEdgeVO;
import org.flowengine.asset.application.vo.IdcTopoNodeVO;
import org.flowengine.asset.domain.model.query.IdcCableQuery;
import org.flowengine.asset.domain.model.query.IdcIpAddrQuery;
import org.flowengine.asset.domain.model.query.IdcIpSubnetQuery;
import org.flowengine.asset.domain.model.query.IdcPortQuery;
import org.flowengine.asset.domain.model.query.IdcRackQuery;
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

/** IDC 赛道接口。 */
@SaCheckLogin
@RestController("assetIdcController")
@RequestMapping("/asset/idc")
@RequiredArgsConstructor
public class IdcController {

    private final IdcAppService service;

    @SaCheckPermission("asset:idc:rack:list")
    @GetMapping("/rack/page")
    public R<PageResult<IdcRackVO>> rackPage(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "20") int pageSize,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String status) {
        return R.ok(service.page(AssetContextFactory.current(), pageNum, pageSize, new IdcRackQuery(keyword, status)));
    }

    @SaCheckPermission("asset:idc:rack:add")
    @PostMapping("/rack")
    public R<IdcRackVO> rackCreate(@RequestBody IdcRackSaveDTO dto) {
        return R.ok(service.create(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:idc:rack:edit")
    @PutMapping("/rack/{id}")
    public R<IdcRackVO> rackUpdate(@PathVariable String id, @RequestBody IdcRackSaveDTO dto) {
        return R.ok(service.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:idc:rack:remove")
    @DeleteMapping("/rack/{id}")
    public R<Void> rackRemove(@PathVariable String id) {
        service.remove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:idc:rack:list")
    @GetMapping("/rack/{id}/units")
    public R<List<IdcRackUnitVO>> rackUnits(@PathVariable String id) {
        return R.ok(service.units(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:idc:rack:edit")
    @PostMapping("/rack/unit")
    public R<IdcRackUnitVO> rackUnitOccupy(@RequestBody IdcRackUnitSaveDTO dto) {
        return R.ok(service.occupyUnit(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:idc:rack:edit")
    @DeleteMapping("/rack/unit/{id}")
    public R<Void> rackUnitRelease(@PathVariable String id) {
        service.releaseUnit(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:idc:ipam:list")
    @GetMapping("/subnet/page")
    public R<PageResult<IdcIpSubnetVO>> subnetPage(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "20") int pageSize,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String status) {
        return R.ok(service.subnetPage(AssetContextFactory.current(), pageNum, pageSize, new IdcIpSubnetQuery(keyword, status)));
    }

    @SaCheckPermission("asset:idc:ipam:add")
    @PostMapping("/subnet")
    public R<IdcIpSubnetVO> subnetCreate(@RequestBody IdcIpSubnetSaveDTO dto) {
        return R.ok(service.subnetCreate(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:idc:ipam:edit")
    @PutMapping("/subnet/{id}")
    public R<IdcIpSubnetVO> subnetUpdate(@PathVariable String id, @RequestBody IdcIpSubnetSaveDTO dto) {
        return R.ok(service.subnetUpdate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:idc:ipam:remove")
    @DeleteMapping("/subnet/{id}")
    public R<Void> subnetRemove(@PathVariable String id) {
        service.subnetRemove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:idc:ipam:list")
    @GetMapping("/ip/page")
    public R<PageResult<IdcIpAddrVO>> ipPage(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "20") int pageSize,
                                            @RequestParam(required = false) String subnetId,
                                            @RequestParam(required = false) String ip,
                                            @RequestParam(required = false) String status) {
        return R.ok(service.ipPage(AssetContextFactory.current(), pageNum, pageSize, new IdcIpAddrQuery(subnetId, ip, status)));
    }

    @SaCheckPermission("asset:idc:ipam:add")
    @PostMapping("/ip")
    public R<IdcIpAddrVO> ipCreate(@RequestBody IdcIpAddrSaveDTO dto) {
        return R.ok(service.ipCreate(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:idc:ipam:edit")
    @PutMapping("/ip/{id}")
    public R<IdcIpAddrVO> ipUpdate(@PathVariable String id, @RequestBody IdcIpAddrSaveDTO dto) {
        return R.ok(service.ipUpdate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:idc:ipam:remove")
    @DeleteMapping("/ip/{id}")
    public R<Void> ipRemove(@PathVariable String id) {
        service.ipRemove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:idc:port:list")
    @GetMapping("/port/page")
    public R<PageResult<IdcPortVO>> portPage(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "20") int pageSize,
                                            @RequestParam(required = false) String assetId,
                                            @RequestParam(required = false) String status) {
        return R.ok(service.portPage(AssetContextFactory.current(), pageNum, pageSize, new IdcPortQuery(assetId, status)));
    }

    @SaCheckPermission("asset:idc:port:add")
    @PostMapping("/port")
    public R<IdcPortVO> portCreate(@RequestBody IdcPortSaveDTO dto) {
        return R.ok(service.portCreate(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:idc:port:edit")
    @PutMapping("/port/{id}")
    public R<IdcPortVO> portUpdate(@PathVariable String id, @RequestBody IdcPortSaveDTO dto) {
        return R.ok(service.portUpdate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:idc:port:remove")
    @DeleteMapping("/port/{id}")
    public R<Void> portRemove(@PathVariable String id) {
        service.portRemove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:idc:cable:list")
    @GetMapping("/cable/page")
    public R<PageResult<IdcCableVO>> cablePage(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "20") int pageSize,
                                              @RequestParam(required = false) String status) {
        return R.ok(service.cablePage(AssetContextFactory.current(), pageNum, pageSize, new IdcCableQuery(status)));
    }

    @SaCheckPermission("asset:idc:cable:add")
    @PostMapping("/cable")
    public R<IdcCableVO> cableCreate(@RequestBody IdcCableSaveDTO dto) {
        return R.ok(service.cableCreate(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:idc:cable:edit")
    @PutMapping("/cable/{id}")
    public R<IdcCableVO> cableUpdate(@PathVariable String id, @RequestBody IdcCableSaveDTO dto) {
        return R.ok(service.cableUpdate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:idc:cable:remove")
    @DeleteMapping("/cable/{id}")
    public R<Void> cableRemove(@PathVariable String id) {
        service.cableRemove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:idc:topo:list")
    @GetMapping("/topo/data")
    public R<TopoDataVO> topoData() {
        return R.ok(service.topoData(AssetContextFactory.current()));
    }

    @SaCheckPermission("asset:idc:topo:edit")
    @PostMapping("/topo/node")
    public R<IdcTopoNodeVO> topoNodeSave(@RequestBody TopoNodeDTO dto) {
        return R.ok(service.topoNodeSave(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:idc:topo:edit")
    @PostMapping("/topo/edge")
    public R<IdcTopoEdgeVO> topoEdgeAdd(@RequestBody TopoEdgeDTO dto) {
        return R.ok(service.topoEdgeAdd(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:idc:topo:edit")
    @DeleteMapping("/topo/edge/{id}")
    public R<Void> topoEdgeRemove(@PathVariable String id) {
        service.topoEdgeRemove(AssetContextFactory.current(), id);
        return R.ok();
    }
}
