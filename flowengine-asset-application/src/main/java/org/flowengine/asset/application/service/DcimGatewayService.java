package org.flowengine.asset.application.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.vo.DcimGatewayAdapterVO;
import org.flowengine.asset.application.vo.DcimGatewayReportVO;
import org.flowengine.asset.domain.model.entity.DcimMonitorPoint;
import org.flowengine.asset.domain.model.repository.DcimMonitorPointRepository;
import org.flowengine.common.core.domain.R;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

/**
 * DCIM 动环采集网关：南向适配 + 北向上报。
 *
 * <p>真实工作链路：外部采集器（现场网关 / 边缘盒子 / 第三方系统）通过 HTTP-JSON 北向接口
 * 把测点推进来，网关按「来源 + 点位名」幂等 upsert 到 fe_dcim_monitor_point，
 * 写库时 isDemo=false、integrationSource 标注为采集器名，绝不当作演示值。</p>
 *
 * <p>四种南向协议（Modbus TCP / Modbus RTU / SNMP v2c / MQTT）以适配器契约清单暴露：
 * 设备未接入前状态为「待接入」，不在无设备环境下伪造采集数据；接入现场设备后按契约实现读取器
 * 并调用本服务的 report 即可写库，无需改动北向与页面。</p>
 */
@Service
@RequiredArgsConstructor
public class DcimGatewayService {

    private final DcimMonitorPointRepository monitorRepository;
    private final AssetLogWriter logWriter;

    /** 四协议适配器契约；接入状态由现场实施推进，未接入前明确标注。 */
    public R<List<DcimGatewayAdapterVO>> adapters() {
        return R.ok(List.of(
                adapter("MODBUS_TCP", "Modbus TCP", "PLC / 电表 / UPS 网口", "寄存器轮询 03/04 功能码", "待接入"),
                adapter("MODBUS_RTU", "Modbus RTU", "串口传感器 / 旧型动环", "RS485 串口，9600~115200 波特率", "待接入"),
                adapter("SNMP_V2C", "SNMP v2c", "UPS / 空调 / 交换机", "GetBulk 批量读取 OID", "待接入"),
                adapter("MQTT", "MQTT", "边缘网关 / 无线传感器", "订阅主题，JSON 载荷上报", "待接入"),
                adapter("HTTP_JSON", "HTTP-JSON", "第三方平台 / 自研采集器", "北向 POST 上报，已可用", "已就绪")
        ));
    }

    /**
     * 北向 HTTP-JSON 上报：按「来源 + 点位名」幂等 upsert 监测点。
     * 只有真实采集器调用；网关不生成演示数据，isDemo 恒为 false。
     */
    public R<DcimGatewayReportVO> report(AssetContext ctx, String source, String pointName, String type,
                                         String value, String threshold, String status, Long deviceId) {
        if (source == null || source.isBlank() || pointName == null || pointName.isBlank()) {
            return R.fail("source 与 pointName 不能为空");
        }
        String safeSource = source.trim();
        String safeName = pointName.trim();
        String safeType = type == null || type.isBlank() ? "其他" : type.trim();
        String safeStatus = status == null || status.isBlank() ? "正常" : status.trim();

        List<DcimMonitorPoint> existing = monitorRepository.findAll(ctx.tenantId()).stream()
                .filter(p -> safeSource.equals(p.getIntegrationSource()) && safeName.equals(p.getPointName()))
                .toList();
        DcimMonitorPoint point = existing.isEmpty() ? new DcimMonitorPoint() : existing.get(0);
        boolean created = existing.isEmpty();
        point.setPointName(safeName);
        point.setType(safeType);
        point.setDeviceId(deviceId);
        point.setIntegrationSource(safeSource);
        point.setThreshold(threshold);
        point.setStatus(safeStatus);
        point.setValue(value);
        point.setIsDemo(false);
        point.setTenantId(ctx.tenantId());
        if (created) {
            point.setCreateBy(ctx.userId());
            point.setCreateTime(LocalDateTime.now());
        }
        point.setUpdateBy(ctx.userId());
        point.setUpdateTime(LocalDateTime.now());
        DcimMonitorPoint saved = monitorRepository.save(point);
        logWriter.audit(ctx, "fe_dcim_monitor_point", saved.getId(), created ? "GATEWAY_ADD" : "GATEWAY_UPDATE",
                Map.of(), Map.of("source", safeSource, "pointName", safeName));
        return R.ok(new DcimGatewayReportVO(saved.getId(), safeName, safeSource, created ? "CREATED" : "UPDATED"));
    }

    private DcimGatewayAdapterVO adapter(String code, String name, String device, String mode, String state) {
        return new DcimGatewayAdapterVO(code, name, device, mode, state);
    }
}
