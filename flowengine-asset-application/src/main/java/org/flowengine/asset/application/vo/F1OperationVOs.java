package org.flowengine.asset.application.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** F1 三赛道复合出参。为什么集中：这些不是单表映射，单独成类比塞进实体 VO 更清晰。 */
public final class F1OperationVOs {

    private F1OperationVOs() {
    }

    /** 拓扑画布数据：节点与边分离，前端按 ID 渲染。 */
    public static class TopoDataVO {
        private List<IdcTopoNodeVO> nodes;
        private List<IdcTopoEdgeVO> edges;

        public List<IdcTopoNodeVO> getNodes() { return nodes; }
        public void setNodes(List<IdcTopoNodeVO> nodes) { this.nodes = nodes; }
        public List<IdcTopoEdgeVO> getEdges() { return edges; }
        public void setEdges(List<IdcTopoEdgeVO> edges) { this.edges = edges; }
    }

    /** OEE 汇总：按设备/期间聚合的均值与综合效率。 */
    public static class OeeSummaryVO {
        private String assetId;
        private String statDateFrom;
        private String statDateTo;
        private int recordCount;
        private BigDecimal availability;
        private BigDecimal performance;
        private BigDecimal quality;
        private BigDecimal oee;

        public String getAssetId() { return assetId; }
        public void setAssetId(String assetId) { this.assetId = assetId; }
        public String getStatDateFrom() { return statDateFrom; }
        public void setStatDateFrom(String statDateFrom) { this.statDateFrom = statDateFrom; }
        public String getStatDateTo() { return statDateTo; }
        public void setStatDateTo(String statDateTo) { this.statDateTo = statDateTo; }
        public int getRecordCount() { return recordCount; }
        public void setRecordCount(int recordCount) { this.recordCount = recordCount; }
        public BigDecimal getAvailability() { return availability; }
        public void setAvailability(BigDecimal availability) { this.availability = availability; }
        public BigDecimal getPerformance() { return performance; }
        public void setPerformance(BigDecimal performance) { this.performance = performance; }
        public BigDecimal getQuality() { return quality; }
        public void setQuality(BigDecimal quality) { this.quality = quality; }
        public BigDecimal getOee() { return oee; }
        public void setOee(BigDecimal oee) { this.oee = oee; }
    }

    /** 可靠性汇总结果。 */
    public static class ReliabilityVO {
        private String assetId;
        private int faultCount;
        private BigDecimal mtbfHours;
        private BigDecimal mttrHours;
        private BigDecimal availability;

        public String getAssetId() { return assetId; }
        public void setAssetId(String assetId) { this.assetId = assetId; }
        public int getFaultCount() { return faultCount; }
        public void setFaultCount(int faultCount) { this.faultCount = faultCount; }
        public BigDecimal getMtbfHours() { return mtbfHours; }
        public void setMtbfHours(BigDecimal mtbfHours) { this.mtbfHours = mtbfHours; }
        public BigDecimal getMttrHours() { return mttrHours; }
        public void setMttrHours(BigDecimal mttrHours) { this.mttrHours = mttrHours; }
        public BigDecimal getAvailability() { return availability; }
        public void setAvailability(BigDecimal availability) { this.availability = availability; }
    }

    /** 定修执行结果：执行后生成的定修工单号。 */
    public record PmExecuteVO(String planId, String workOrderNo) {
    }

    /** CMDB 影响分析：层级分组，每层列出受影响资产。 */
    public static class ImpactVO {
        private String rootAssetId;
        private List<ImpactLevel> levels;

        public String getRootAssetId() { return rootAssetId; }
        public void setRootAssetId(String rootAssetId) { this.rootAssetId = rootAssetId; }
        public List<ImpactLevel> getLevels() { return levels; }
        public void setLevels(List<ImpactLevel> levels) { this.levels = levels; }
    }

    public static class ImpactLevel {
        private int level;
        private List<ImpactAsset> assets;

        public int getLevel() { return level; }
        public void setLevel(int level) { this.level = level; }
        public List<ImpactAsset> getAssets() { return assets; }
        public void setAssets(List<ImpactAsset> assets) { this.assets = assets; }
    }

    public static class ImpactAsset {
        private String assetId;
        private String assetName;
        private String relationType;

        public String getAssetId() { return assetId; }
        public void setAssetId(String assetId) { this.assetId = assetId; }
        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }
        public String getRelationType() { return relationType; }
        public void setRelationType(String relationType) { this.relationType = relationType; }
    }
}
