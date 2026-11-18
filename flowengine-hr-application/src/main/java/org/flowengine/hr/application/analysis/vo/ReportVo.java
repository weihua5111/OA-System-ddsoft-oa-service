package org.flowengine.hr.application.analysis.vo;

import lombok.Data;
import org.flowengine.hr.application.analysis.support.ReportRules;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 标准报表出参（B4-T1，GET /hr/report/{key}）。
 * 20261117-chenweihua：列定义/行投影/掩码照前端 report/definitions.ts 冻结口径
 * （ReportRules 纯构建器）；预览/导出共用同一掩码投影（无 SALARY_VIEW 薪资列 ****，
 * 不存在「预览掩码导出明文」旁路）。months 为月轴（倒序最新在前，仅月报类报表非空），
 * month 为本次构建月（缺省回最新可选月，月轴空落空串预览空态承接）。
 */
@Data
public class ReportVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 报表 key（白名单 6 值） */
    private String key;

    /** 报表中文名 */
    private String label;

    /** 本次构建月 yyyy-MM（全量台账报表恒空串） */
    private String month;

    /** 可选月轴（倒序最新在前；全量台账报表空列表） */
    private List<String> months = new ArrayList<>();

    /** 列定义（导出列与预览列同源） */
    private List<ReportRules.ColumnDef> columns = new ArrayList<>();

    /** 行投影（含 id 键；薪资列已按字段权限掩码） */
    private List<Map<String, Object>> rows = new ArrayList<>();

    /** 是否本部门子树口径（deptManager=true，hrAdmin=false） */
    private boolean deptScoped;
}
