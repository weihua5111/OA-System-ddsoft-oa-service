package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F1OperationDTOs.TopoEdgeDTO;
import org.flowengine.asset.application.dto.F1OperationDTOs.TopoNodeDTO;
import org.flowengine.asset.application.dto.IdcCableSaveDTO;
import org.flowengine.asset.application.dto.IdcIpAddrSaveDTO;
import org.flowengine.asset.application.dto.IdcIpSubnetSaveDTO;
import org.flowengine.asset.application.dto.IdcPortSaveDTO;
import org.flowengine.asset.application.dto.IdcRackSaveDTO;
import org.flowengine.asset.application.dto.IdcRackUnitSaveDTO;
import org.flowengine.asset.application.vo.F1OperationVOs.TopoDataVO;
import org.flowengine.asset.application.vo.IdcCableVO;
import org.flowengine.asset.application.vo.IdcIpAddrVO;
import org.flowengine.asset.application.vo.IdcIpSubnetVO;
import org.flowengine.asset.application.vo.IdcPortVO;
import org.flowengine.asset.application.vo.IdcRackUnitVO;
import org.flowengine.asset.application.vo.IdcRackVO;
import org.flowengine.asset.application.vo.IdcTopoEdgeVO;
import org.flowengine.asset.application.vo.IdcTopoNodeVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetIdcCable;
import org.flowengine.asset.domain.model.entity.AssetIdcIpAddr;
import org.flowengine.asset.domain.model.entity.AssetIdcIpSubnet;
import org.flowengine.asset.domain.model.entity.AssetIdcPort;
import org.flowengine.asset.domain.model.entity.AssetIdcRack;
import org.flowengine.asset.domain.model.entity.AssetIdcRackUnit;
import org.flowengine.asset.domain.model.entity.AssetIdcTopoEdge;
import org.flowengine.asset.domain.model.entity.AssetIdcTopoNode;
import org.flowengine.asset.domain.model.query.IdcCableQuery;
import org.flowengine.asset.domain.model.query.IdcIpAddrQuery;
import org.flowengine.asset.domain.model.query.IdcIpSubnetQuery;
import org.flowengine.asset.domain.model.query.IdcPortQuery;
import org.flowengine.asset.domain.model.query.IdcRackQuery;
import org.flowengine.asset.domain.model.repository.AssetIdcCableRepository;
import org.flowengine.asset.domain.model.repository.AssetIdcIpAddrRepository;
import org.flowengine.asset.domain.model.repository.AssetIdcIpSubnetRepository;
import org.flowengine.asset.domain.model.repository.AssetIdcPortRepository;
import org.flowengine.asset.domain.model.repository.AssetIdcRackRepository;
import org.flowengine.asset.domain.model.repository.AssetIdcRackUnitRepository;
import org.flowengine.asset.domain.model.repository.AssetIdcTopoEdgeRepository;
import org.flowengine.asset.domain.model.repository.AssetIdcTopoNodeRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.asset.domain.service.IdcPolicy;
import org.flowengine.asset.domain.service.IpamPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * IDC 赛道编排。为什么把 U 位分配放在同一事务：占用行与机柜已用 U 位必须一起成功或一起回滚，
 * 否则会出现「占用已建但容量未加」的脏数据；拓扑节点与边按 ID 引用资产，删除不级联。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class IdcAppService {

    private final AssetIdcRackRepository rackRepository;
    private final AssetIdcRackUnitRepository unitRepository;
    private final AssetIdcIpSubnetRepository subnetRepository;
    private final AssetIdcIpAddrRepository ipRepository;
    private final AssetIdcPortRepository portRepository;
    private final AssetIdcCableRepository cableRepository;
    private final AssetIdcTopoNodeRepository nodeRepository;
    private final AssetIdcTopoEdgeRepository edgeRepository;
    private final AssetLogWriter logWriter;

    // ---------- 机柜 ----------
    public PageResult<IdcRackVO> page(AssetContext ctx, int pageNum, int pageSize, IdcRackQuery query) {
        return F0Page.map(rackRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::idcRack);
    }

    public IdcRackVO create(AssetContext ctx, IdcRackSaveDTO dto) {
        if (dto.rackCode() == null || dto.rackCode().isBlank()) {
            throw new ServiceException("[ASSET_001] 机柜编码不能为空");
        }
        if (rackRepository.findByRackCode(ctx.tenantId(), dto.rackCode()).isPresent()) {
            throw new ServiceException("[ASSET_009] 机柜编码已存在：" + dto.rackCode());
        }
        AssetIdcRack rack = new AssetIdcRack();
        applyRack(rack, dto);
        rack.setUsedU(0);
        rack.setTenantId(ctx.tenantId());
        rack.setStatus(dto.status() == null ? "ACTIVE" : dto.status());
        rack.setCreateBy(ctx.userId());
        rack.setCreateTime(LocalDateTime.now());
        AssetIdcRack saved = rackRepository.save(rack);
        logWriter.audit(ctx, "fe_asset_rack", saved.getId(), "ADD", Map.of(), Map.of("rackCode", saved.getRackCode()));
        return F1Assembler.idcRack(saved);
    }

    public IdcRackVO update(AssetContext ctx, String id, IdcRackSaveDTO dto) {
        AssetIdcRack rack = requireRack(ctx, id);
        applyRack(rack, dto);
        rack.setUpdateBy(ctx.userId());
        rack.setUpdateTime(LocalDateTime.now());
        AssetIdcRack saved = rackRepository.save(rack);
        logWriter.audit(ctx, "fe_asset_rack", saved.getId(), "EDIT", Map.of(), Map.of("rackCode", saved.getRackCode()));
        return F1Assembler.idcRack(saved);
    }

    public void remove(AssetContext ctx, String id) {
        AssetIdcRack rack = requireRack(ctx, id);
        logWriter.audit(ctx, "fe_asset_rack", rack.getId(), "REMOVE", Map.of(), Map.of());
        rack.setDelFlag("1");
        rack.setUpdateBy(ctx.userId());
        rack.setUpdateTime(LocalDateTime.now());
        rackRepository.save(rack);
    }

    public List<IdcRackUnitVO> units(AssetContext ctx, String id) {
        requireRack(ctx, id);
        return unitRepository.findByRackId(ctx.tenantId(), AssetIds.parse(id)).stream()
                .map(F1Assembler::idcRackUnit).toList();
    }

    /** 占用 U 位：校验区间合法与不重叠后，同事务回写机柜已用 U 位。 */
    public IdcRackUnitVO occupyUnit(AssetContext ctx, IdcRackUnitSaveDTO dto) {
        AssetIdcRack rack = requireRack(ctx, dto.rackId());
        List<int[]> occupied = new ArrayList<>();
        for (AssetIdcRackUnit u : unitRepository.findByRackId(ctx.tenantId(), rack.getId())) {
            occupied.add(new int[]{u.getUStart(), u.getUCount()});
        }
        int total = rack.getUTotal() == null ? 0 : rack.getUTotal();
        int used = rack.getUsedU() == null ? 0 : rack.getUsedU();
        int newUsed = IdcPolicy.assertAllocatable(total, used, dto.uStart(), dto.uCount(), occupied);
        AssetIdcRackUnit unit = new AssetIdcRackUnit();
        unit.setTenantId(ctx.tenantId());
        unit.setRackId(rack.getId());
        unit.setUStart(dto.uStart());
        unit.setUCount(dto.uCount());
        unit.setAssetId(AssetIds.parseOptional(dto.assetId()));
        unit.setDeviceName(dto.deviceName());
        unit.setStatus("OCCUPIED");
        unit.setCreateBy(ctx.userId());
        unit.setCreateTime(LocalDateTime.now());
        AssetIdcRackUnit saved = unitRepository.save(unit);
        rack.setUsedU(newUsed);
        rack.setUpdateBy(ctx.userId());
        rack.setUpdateTime(LocalDateTime.now());
        rackRepository.save(rack);
        logWriter.audit(ctx, "fe_asset_rack_unit", saved.getId(), EventType.RACK_U_ALLOCATED.code(),
                Map.of(), Map.of("rackId", String.valueOf(rack.getId()), "uStart", dto.uStart()));
        return F1Assembler.idcRackUnit(saved);
    }

    /** 释放 U 位：逻辑删占用行并回退机柜已用 U 位，避免容量虚高。 */
    public void releaseUnit(AssetContext ctx, String id) {
        AssetIdcRackUnit unit = unitRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] U 位占用记录不存在"));
        AssetIdcRack rack = requireRack(ctx, String.valueOf(unit.getRackId()));
        unit.setDelFlag("1");
        unit.setStatus("FREE");
        unit.setUpdateBy(ctx.userId());
        unit.setUpdateTime(LocalDateTime.now());
        unitRepository.save(unit);
        rack.setUsedU(IdcPolicy.release(rack.getUsedU() == null ? 0 : rack.getUsedU(),
                unit.getUCount() == null ? 0 : unit.getUCount()));
        rack.setUpdateBy(ctx.userId());
        rack.setUpdateTime(LocalDateTime.now());
        rackRepository.save(rack);
        logWriter.audit(ctx, "fe_asset_rack_unit", unit.getId(), EventType.RACK_U_RELEASED.code(),
                Map.of(), Map.of("rackId", String.valueOf(rack.getId())));
    }

    // ---------- 网段 ----------
    public PageResult<IdcIpSubnetVO> subnetPage(AssetContext ctx, int pageNum, int pageSize, IdcIpSubnetQuery query) {
        return F0Page.map(subnetRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::idcIpSubnet);
    }

    public IdcIpSubnetVO subnetCreate(AssetContext ctx, IdcIpSubnetSaveDTO dto) {
        IpamPolicy.parse(dto.subnetCidr());
        if (subnetRepository.findByCidr(ctx.tenantId(), dto.subnetCidr()).isPresent()) {
            throw new ServiceException("[ASSET_009] 网段已存在：" + dto.subnetCidr());
        }
        AssetIdcIpSubnet subnet = new AssetIdcIpSubnet();
        subnet.setTenantId(ctx.tenantId());
        subnet.setSubnetCidr(dto.subnetCidr());
        subnet.setSubnetName(dto.subnetName());
        subnet.setGateway(dto.gateway());
        subnet.setVlanId(dto.vlanId());
        subnet.setIpVersion(dto.ipVersion() == null ? "IPV4" : dto.ipVersion());
        subnet.setStatus(dto.status() == null ? "ACTIVE" : dto.status());
        subnet.setCreateBy(ctx.userId());
        subnet.setCreateTime(LocalDateTime.now());
        AssetIdcIpSubnet saved = subnetRepository.save(subnet);
        logWriter.audit(ctx, "fe_asset_ip_subnet", saved.getId(), "ADD", Map.of(), Map.of("subnetCidr", saved.getSubnetCidr()));
        return F1Assembler.idcIpSubnet(saved);
    }

    public IdcIpSubnetVO subnetUpdate(AssetContext ctx, String id, IdcIpSubnetSaveDTO dto) {
        AssetIdcIpSubnet subnet = requireSubnet(ctx, id);
        IpamPolicy.parse(dto.subnetCidr());
        subnet.setSubnetCidr(dto.subnetCidr());
        subnet.setSubnetName(dto.subnetName());
        subnet.setGateway(dto.gateway());
        subnet.setVlanId(dto.vlanId());
        subnet.setIpVersion(dto.ipVersion());
        subnet.setStatus(dto.status());
        subnet.setUpdateBy(ctx.userId());
        subnet.setUpdateTime(LocalDateTime.now());
        AssetIdcIpSubnet saved = subnetRepository.save(subnet);
        logWriter.audit(ctx, "fe_asset_ip_subnet", saved.getId(), "EDIT", Map.of(), Map.of("subnetCidr", saved.getSubnetCidr()));
        return F1Assembler.idcIpSubnet(saved);
    }

    public void subnetRemove(AssetContext ctx, String id) {
        AssetIdcIpSubnet subnet = requireSubnet(ctx, id);
        logWriter.audit(ctx, "fe_asset_ip_subnet", subnet.getId(), "REMOVE", Map.of(), Map.of());
        subnet.setDelFlag("1");
        subnet.setUpdateBy(ctx.userId());
        subnet.setUpdateTime(LocalDateTime.now());
        subnetRepository.save(subnet);
    }

    // ---------- IP ----------
    public PageResult<IdcIpAddrVO> ipPage(AssetContext ctx, int pageNum, int pageSize, IdcIpAddrQuery query) {
        return F0Page.map(ipRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::idcIpAddr);
    }

    public IdcIpAddrVO ipCreate(AssetContext ctx, IdcIpAddrSaveDTO dto) {
        AssetIdcIpSubnet subnet = requireSubnet(ctx, dto.subnetId());
        IpamPolicy.assertIpInRange(subnet.getSubnetCidr(), dto.ip());
        if (ipRepository.findByIp(ctx.tenantId(), subnet.getId(), dto.ip()).isPresent()) {
            throw new ServiceException("[ASSET_009] IP 已存在：" + dto.ip());
        }
        Long assetId = AssetIds.parseOptional(dto.bindAssetId());
        if (dto.isPrimary() != null && dto.isPrimary() == 1 && assetId != null) {
            boolean primaryExists = ipRepository.findBySubnetId(ctx.tenantId(), subnet.getId()).stream()
                    .anyMatch(ip -> assetId.equals(ip.getBindAssetId())
                            && ip.getIsPrimary() != null && ip.getIsPrimary() == 1);
            IpamPolicy.assertPrimaryUnique(primaryExists);
        }
        AssetIdcIpAddr ip = new AssetIdcIpAddr();
        ip.setTenantId(ctx.tenantId());
        ip.setSubnetId(subnet.getId());
        ip.setIp(dto.ip());
        ip.setMac(dto.mac());
        ip.setBindAssetId(assetId);
        ip.setBindPort(dto.bindPort());
        ip.setIsPrimary(dto.isPrimary() == null ? 0 : dto.isPrimary());
        ip.setStatus(dto.status() == null ? "FREE" : dto.status());
        ip.setCreateBy(ctx.userId());
        ip.setCreateTime(LocalDateTime.now());
        AssetIdcIpAddr saved = ipRepository.save(ip);
        logWriter.audit(ctx, "fe_asset_ip_addr", saved.getId(), EventType.IPAM_ALLOCATED.code(),
                Map.of(), Map.of("ip", saved.getIp()));
        return F1Assembler.idcIpAddr(saved);
    }

    public IdcIpAddrVO ipUpdate(AssetContext ctx, String id, IdcIpAddrSaveDTO dto) {
        AssetIdcIpAddr ip = ipRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] IP 记录不存在"));
        ip.setMac(dto.mac());
        ip.setBindAssetId(AssetIds.parseOptional(dto.bindAssetId()));
        ip.setBindPort(dto.bindPort());
        ip.setIsPrimary(dto.isPrimary());
        ip.setStatus(dto.status());
        ip.setUpdateBy(ctx.userId());
        ip.setUpdateTime(LocalDateTime.now());
        AssetIdcIpAddr saved = ipRepository.save(ip);
        logWriter.audit(ctx, "fe_asset_ip_addr", saved.getId(), "EDIT", Map.of(), Map.of("ip", saved.getIp()));
        return F1Assembler.idcIpAddr(saved);
    }

    public void ipRemove(AssetContext ctx, String id) {
        AssetIdcIpAddr ip = ipRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] IP 记录不存在"));
        logWriter.audit(ctx, "fe_asset_ip_addr", ip.getId(), "REMOVE", Map.of(), Map.of());
        ip.setDelFlag("1");
        ip.setUpdateBy(ctx.userId());
        ip.setUpdateTime(LocalDateTime.now());
        ipRepository.save(ip);
    }

    // ---------- 端口 ----------
    public PageResult<IdcPortVO> portPage(AssetContext ctx, int pageNum, int pageSize, IdcPortQuery query) {
        return F0Page.map(portRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::idcPort);
    }

    public IdcPortVO portCreate(AssetContext ctx, IdcPortSaveDTO dto) {
        AssetIdcPort port = new AssetIdcPort();
        port.setTenantId(ctx.tenantId());
        port.setAssetId(AssetIds.parseOptional(dto.assetId()));
        port.setPortName(dto.portName());
        port.setPortType(dto.portType());
        port.setSpeed(dto.speed());
        port.setMac(dto.mac());
        port.setStatus(dto.status() == null ? "ACTIVE" : dto.status());
        port.setCreateBy(ctx.userId());
        port.setCreateTime(LocalDateTime.now());
        AssetIdcPort saved = portRepository.save(port);
        logWriter.audit(ctx, "fe_asset_port", saved.getId(), "ADD", Map.of(), Map.of("portName", saved.getPortName()));
        return F1Assembler.idcPort(saved);
    }

    public IdcPortVO portUpdate(AssetContext ctx, String id, IdcPortSaveDTO dto) {
        AssetIdcPort port = portRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 端口不存在"));
        port.setAssetId(AssetIds.parseOptional(dto.assetId()));
        port.setPortName(dto.portName());
        port.setPortType(dto.portType());
        port.setSpeed(dto.speed());
        port.setMac(dto.mac());
        port.setStatus(dto.status());
        port.setUpdateBy(ctx.userId());
        port.setUpdateTime(LocalDateTime.now());
        AssetIdcPort saved = portRepository.save(port);
        logWriter.audit(ctx, "fe_asset_port", saved.getId(), "EDIT", Map.of(), Map.of("portName", saved.getPortName()));
        return F1Assembler.idcPort(saved);
    }

    public void portRemove(AssetContext ctx, String id) {
        AssetIdcPort port = portRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 端口不存在"));
        logWriter.audit(ctx, "fe_asset_port", port.getId(), "REMOVE", Map.of(), Map.of());
        port.setDelFlag("1");
        port.setUpdateBy(ctx.userId());
        port.setUpdateTime(LocalDateTime.now());
        portRepository.save(port);
    }

    // ---------- 线缆 ----------
    public PageResult<IdcCableVO> cablePage(AssetContext ctx, int pageNum, int pageSize, IdcCableQuery query) {
        return F0Page.map(cableRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::idcCable);
    }

    public IdcCableVO cableCreate(AssetContext ctx, IdcCableSaveDTO dto) {
        AssetIdcCable cable = new AssetIdcCable();
        cable.setTenantId(ctx.tenantId());
        cable.setFromPortId(AssetIds.parseOptional(dto.fromPortId()));
        cable.setToPortId(AssetIds.parseOptional(dto.toPortId()));
        cable.setCableType(dto.cableType());
        cable.setLengthM(dto.lengthM());
        cable.setStatus(dto.status() == null ? "ACTIVE" : dto.status());
        cable.setCreateBy(ctx.userId());
        cable.setCreateTime(LocalDateTime.now());
        AssetIdcCable saved = cableRepository.save(cable);
        logWriter.audit(ctx, "fe_asset_cable", saved.getId(), "ADD", Map.of(), Map.of("cableType", saved.getCableType()));
        return F1Assembler.idcCable(saved);
    }

    public IdcCableVO cableUpdate(AssetContext ctx, String id, IdcCableSaveDTO dto) {
        AssetIdcCable cable = cableRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 线缆不存在"));
        cable.setFromPortId(AssetIds.parseOptional(dto.fromPortId()));
        cable.setToPortId(AssetIds.parseOptional(dto.toPortId()));
        cable.setCableType(dto.cableType());
        cable.setLengthM(dto.lengthM());
        cable.setStatus(dto.status());
        cable.setUpdateBy(ctx.userId());
        cable.setUpdateTime(LocalDateTime.now());
        AssetIdcCable saved = cableRepository.save(cable);
        logWriter.audit(ctx, "fe_asset_cable", saved.getId(), "EDIT", Map.of(), Map.of("cableType", saved.getCableType()));
        return F1Assembler.idcCable(saved);
    }

    public void cableRemove(AssetContext ctx, String id) {
        AssetIdcCable cable = cableRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 线缆不存在"));
        logWriter.audit(ctx, "fe_asset_cable", cable.getId(), "REMOVE", Map.of(), Map.of());
        cable.setDelFlag("1");
        cable.setUpdateBy(ctx.userId());
        cable.setUpdateTime(LocalDateTime.now());
        cableRepository.save(cable);
    }

    // ---------- 拓扑 ----------
    public TopoDataVO topoData(AssetContext ctx) {
        TopoDataVO vo = new TopoDataVO();
        vo.setNodes(nodeRepository.findAll(ctx.tenantId()).stream().map(F1Assembler::idcTopoNode).toList());
        vo.setEdges(edgeRepository.findAll(ctx.tenantId()).stream().map(F1Assembler::idcTopoEdge).toList());
        return vo;
    }

    /** 保存节点坐标：id 为空新增，非空更新，避免前端每次拖动都产生新节点。 */
    public IdcTopoNodeVO topoNodeSave(AssetContext ctx, TopoNodeDTO dto) {
        AssetIdcTopoNode node;
        boolean create = dto.id() == null || dto.id().isBlank();
        if (create) {
            node = new AssetIdcTopoNode();
            node.setTenantId(ctx.tenantId());
            node.setAssetId(AssetIds.parse(dto.assetId()));
            node.setStatus("ACTIVE");
            node.setCreateBy(ctx.userId());
            node.setCreateTime(LocalDateTime.now());
        } else {
            node = nodeRepository.findById(ctx.tenantId(), AssetIds.parse(dto.id()))
                    .orElseThrow(() -> new ServiceException("[ASSET_002] 拓扑节点不存在"));
            node.setUpdateBy(ctx.userId());
            node.setUpdateTime(LocalDateTime.now());
        }
        node.setPosX(dto.posX());
        node.setPosY(dto.posY());
        AssetIdcTopoNode saved = nodeRepository.save(node);
        logWriter.audit(ctx, "fe_asset_topo_node", saved.getId(), EventType.TOPO_CHANGED.code(),
                Map.of(), Map.of("assetId", dto.assetId()));
        return F1Assembler.idcTopoNode(saved);
    }

    public IdcTopoEdgeVO topoEdgeAdd(AssetContext ctx, TopoEdgeDTO dto) {
        AssetIdcTopoEdge edge = new AssetIdcTopoEdge();
        edge.setTenantId(ctx.tenantId());
        edge.setFromAssetId(AssetIds.parse(dto.fromAssetId()));
        edge.setToAssetId(AssetIds.parse(dto.toAssetId()));
        edge.setEdgeType(dto.edgeType());
        edge.setLabel(dto.label());
        edge.setCreateBy(ctx.userId());
        edge.setCreateTime(LocalDateTime.now());
        AssetIdcTopoEdge saved = edgeRepository.save(edge);
        logWriter.audit(ctx, "fe_asset_topo_edge", saved.getId(), EventType.TOPO_CHANGED.code(),
                Map.of(), Map.of("fromAssetId", dto.fromAssetId(), "toAssetId", dto.toAssetId()));
        return F1Assembler.idcTopoEdge(saved);
    }

    public void topoEdgeRemove(AssetContext ctx, String id) {
        AssetIdcTopoEdge edge = edgeRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 拓扑边不存在"));
        logWriter.audit(ctx, "fe_asset_topo_edge", edge.getId(), EventType.TOPO_CHANGED.code(),
                Map.of(), Map.of());
        edge.setDelFlag("1");
        edge.setUpdateBy(ctx.userId());
        edge.setUpdateTime(LocalDateTime.now());
        edgeRepository.save(edge);
    }

    // ---------- 内部 ----------
    private AssetIdcRack requireRack(AssetContext ctx, String id) {
        return rackRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 机柜不存在"));
    }

    private AssetIdcIpSubnet requireSubnet(AssetContext ctx, String id) {
        return subnetRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 网段不存在"));
    }

    private void applyRack(AssetIdcRack rack, IdcRackSaveDTO dto) {
        rack.setRackCode(dto.rackCode());
        rack.setRackName(dto.rackName());
        rack.setLocationId(AssetIds.parseOptional(dto.locationId()));
        rack.setUTotal(dto.uTotal());
        rack.setPowerLimitKw(dto.powerLimitKw());
        rack.setWeightLimitKg(dto.weightLimitKg());
        rack.setRowNo(dto.rowNo());
        rack.setColNo(dto.colNo());
        rack.setOrientation(dto.orientation() == null || dto.orientation().isBlank() ? "front" : dto.orientation());
        rack.setStatus(dto.status());
        rack.setRemark(dto.remark());
    }
}
