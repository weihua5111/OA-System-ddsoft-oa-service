package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 指标字典（契约 Indicator）。字段名与前端 types/api/indicator.ts 一一对应，直接序列化即契约形状。
 * precision 是契约字段名（DB 列 precision_val，映射在 converter）；level 是指标分层（一级/二级/三级），
 * 与组织树的 level（数字层级）不是一回事。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "指标字典")
public class IndIndicator {

    private String id;

    private String code;

    private String name;

    private String domain;

    private String unit;

    /** amount 量指标 / rate 率指标 */
    private String kind;

    /** 1 正向（越大越好）/ -1 负向（越小越好） */
    private int dir;

    private String dept;

    private double base;

    private double target;

    private String source;

    private String cycle;

    private String definition;

    private String formula;

    /** 小数位（DB 列 precision_val） */
    private int precision;

    private List<String> boards;

    private String levels;

    private String firstOut;

    private String status;

    private String monitorStatus;

    private String ingestStatus;

    private List<IndCaliber> calibers;

    private IndTech tech;

    /** 业务责任人（口径与业务解释） */
    private String ownerBiz;

    /** 数据责任人（采集与质量） */
    private String ownerData;

    /** 指标分层：一级=企业级结果指标／二级=部门过程指标／三级=岗位行为指标 */
    private String level;

    /** 语义层定义（实体/维度/度量/指标四层） */
    private IndSemantic semantics;

    /** 指标关系：构成/关联/层级（列表/详情不带，relations 端点单独给） */
    private List<IndRelation> relations;

    /** 最近一次数据更新时间（YYYY-MM-DD HH:mm）；缺失表示从未出数 */
    private String dataUpdatedAt;

    // ==================== 领域规则 ====================
    // 原先散在 IndicatorWriteService 的 buildIndicator/applyPatch/toggleStatus 里，实体只是数据袋。
    // 规则跟着数据走：任何入口改这个实体都过同一套缺省与合并口径。
    // id 发号（IdWorker）留在应用层，实体不碰发号器。

    /**
     * 新建缺省（逐行对齐原 buildIndicator，默认值与演示层 demoWriters 一致）：
     * 未填字段落缺省，同时装配默认口径与技术属性。id 由应用层发号后另行 set。
     */
    public void initForCreate(IndIndicatorDraft draft) {
        String cycle = draft.getCycle() != null ? draft.getCycle() : "月";
        String source = draft.getSource() != null ? draft.getSource() : "人工填报";
        boolean rate = "rate".equals(draft.getKind());
        this.code = draft.getCode();
        this.name = draft.getName();
        this.domain = draft.getDomain();
        this.unit = draft.getUnit();
        this.kind = draft.getKind();
        this.dir = draft.getDir() != null ? draft.getDir() : 1;
        this.dept = draft.getDept();
        this.base = draft.getBase() != null ? draft.getBase() : 10;
        this.target = draft.getTarget() != null ? draft.getTarget() : 100;
        this.source = source;
        this.cycle = cycle;
        this.definition = draft.getDefinition() != null ? draft.getDefinition() : draft.getName() + "指标定义。";
        this.formula = draft.getFormula() != null ? draft.getFormula() : "按口径公式计算";
        this.precision = draft.getPrecision() != null ? draft.getPrecision() : 2;
        this.boards = List.of("管制");
        this.levels = draft.getLevels() != null ? draft.getLevels() : "网/省/地";
        this.firstOut = draft.getFirstOut() != null ? draft.getFirstOut() : "每月 5 日前";
        this.status = "启用";
        this.monitorStatus = "未纳入监测";
        this.ingestStatus = "未接入";

        IndCaliber caliber = new IndCaliber();
        caliber.setName("默认口径");
        caliber.setDefaultFlag(true);
        caliber.setEnabled(true);
        caliber.setIngested(false);
        caliber.setNote("新建默认口径");
        List<IndCaliber> caliberList = new ArrayList<>();
        caliberList.add(caliber);
        this.calibers = caliberList;

        IndTech indTech = new IndTech();
        indTech.setPlatformCode("PLT-" + draft.getCode());
        indTech.setAttr(rate ? "率指标" : "量指标");
        indTech.setPersonal("是");
        indTech.setYoyFormula("(本年累计-去年同期累计)/去年同期累计×100%");
        indTech.setMomFormula("(本期-上期)/上期×100%");
        indTech.setDevFormula("(实际值-目标值)/目标值×100%");
        indTech.setValueType(rate ? "相对数" : "绝对数");
        indTech.setMonitorCycle(cycle);
        indTech.setMinCycle(cycle);
        indTech.setSrcSystem(draft.getSrcSystem() != null ? draft.getSrcSystem() : "待溯源");
        indTech.setSrcUnit(draft.getUnit());
        indTech.setSourceWay(source);
        indTech.setRefreshRange("T-1 月");
        indTech.setDispatchFreq("每月 5 日");
        this.tech = indTech;
    }

    /**
     * 补丁应用：null＝本次不改（演示层 Object.assign 语义）。
     * calibers 与 relations 不在此应用：口径整体覆盖是独立存储、关系有独立保存端点，避免双写入口。
     */
    public void applyPatch(IndIndicatorPatch patch) {
        if (patch.getCode() != null) {
            this.code = patch.getCode();
        }
        if (patch.getName() != null) {
            this.name = patch.getName();
        }
        if (patch.getDomain() != null) {
            this.domain = patch.getDomain();
        }
        if (patch.getUnit() != null) {
            this.unit = patch.getUnit();
        }
        if (patch.getKind() != null) {
            this.kind = patch.getKind();
        }
        if (patch.getDir() != null) {
            this.dir = patch.getDir();
        }
        if (patch.getDept() != null) {
            this.dept = patch.getDept();
        }
        if (patch.getBase() != null) {
            this.base = patch.getBase();
        }
        if (patch.getTarget() != null) {
            this.target = patch.getTarget();
        }
        if (patch.getSource() != null) {
            this.source = patch.getSource();
        }
        if (patch.getCycle() != null) {
            this.cycle = patch.getCycle();
        }
        if (patch.getDefinition() != null) {
            this.definition = patch.getDefinition();
        }
        if (patch.getFormula() != null) {
            this.formula = patch.getFormula();
        }
        if (patch.getPrecision() != null) {
            this.precision = patch.getPrecision();
        }
        if (patch.getBoards() != null) {
            this.boards = patch.getBoards();
        }
        if (patch.getLevels() != null) {
            this.levels = patch.getLevels();
        }
        if (patch.getFirstOut() != null) {
            this.firstOut = patch.getFirstOut();
        }
        if (patch.getStatus() != null) {
            this.status = patch.getStatus();
        }
        if (patch.getMonitorStatus() != null) {
            this.monitorStatus = patch.getMonitorStatus();
        }
        if (patch.getIngestStatus() != null) {
            this.ingestStatus = patch.getIngestStatus();
        }
        if (patch.getTech() != null) {
            this.tech = patch.getTech();
        }
        if (patch.getOwnerBiz() != null) {
            this.ownerBiz = patch.getOwnerBiz();
        }
        if (patch.getOwnerData() != null) {
            this.ownerData = patch.getOwnerData();
        }
        if (patch.getLevel() != null) {
            this.level = patch.getLevel();
        }
        if (patch.getSemantics() != null) {
            this.semantics = patch.getSemantics();
        }
        if (patch.getDataUpdatedAt() != null) {
            this.dataUpdatedAt = patch.getDataUpdatedAt();
        }
    }

    /** 启停取反：当前「启用」则停，其余一律视为停用中、切回启用。返回新状态并写回自身。 */
    public String toggleStatus() {
        this.status = "启用".equals(this.status) ? "停用" : "启用";
        return this.status;
    }
}