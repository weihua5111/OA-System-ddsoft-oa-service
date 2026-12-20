package org.flowengine.asset.application.dto;

import java.math.BigDecimal;

/**
 * F1 三赛道操作型入参集中定义。为什么不用 Map：record 明确字段契约，
 * 编译期即可发现字段漂移，避免 Controller 里散落的 get()/类型强转。
 */
public final class F1OperationDTOs {

    private F1OperationDTOs() {
    }

    /** IDC 拓扑节点保存；id 为空新增，非空更新坐标。 */
    public record TopoNodeDTO(String id, String assetId, BigDecimal posX, BigDecimal posY) {
    }

    /** IDC 拓扑连线新增。 */
    public record TopoEdgeDTO(String fromAssetId, String toAssetId, String edgeType, String label) {
    }

    /** ITSM SLA 超时升级；级别与备注可选。 */
    public record SlaEscalateDTO(Integer level, String remark) {
    }

    /** ITSM 变更登记入参；受影响资产由领域分析得出，不由前端指定。 */
    public record ChangeRegisterDTO(String assetId, String changeDesc, String impactLevel) {
    }
}
