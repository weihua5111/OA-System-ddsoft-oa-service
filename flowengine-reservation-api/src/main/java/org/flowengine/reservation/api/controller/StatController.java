package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.DeptStatVO;
import org.flowengine.reservation.application.service.OrderStatApplicationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * 部门统计接口（§1.4 A3 冻结签名）。
 * 20261007-chenweihua：本端点在手册 §1.4 里归属 A3（运行域），权限码为
 * {@code reservation:stat:query} / {@code reservation:stat:export}。
 *
 * <p><b>为什么改读实时聚合而不是 T+1 快照</b>：运营在台账页可以任选日期区间，
 * 包括「今天」；快照是定时任务产出的，查今天必然是一张空表。实时聚合走
 * {@code (slot_date, applicant_dept_id)} 索引，部门数 × 区间天数这个量级完全够用。
 * BI 大屏继续读快照——它 15 秒轮询一次，不能直查订单表（见 {@code BiController}）。
 *
 * <p><b>为什么补 bizForm / deptId 两个入参</b>：前端 {@code stat/index.vue} 一直在传
 * {@code bizForm}，旧实现把它丢了，导致「筛选报名形态」的结果与「不筛选」完全一致——
 * 这种「筛选器静默失效」用户不会报错，只会得出错误结论。deptId 同理。
 *
 * <p><b>为什么权限用 OR</b>：菜单与角色里已经下发的是 {@code reservation:bi:view}，
 * 若只认 {@code reservation:stat:query}，存量账号会集体 403。两个码任一命中即放行，
 * 既对齐 §1.4，也不打断已上线的权限配置。
 *
 * <p><b>为什么权限码写死在注解里而不是抽成常量</b>：注解属性值必须是编译期常量，
 * 而 {@code static final String[]} 的数组初始化<b>不是</b>常量表达式，
 * 抽成常量后 javac 会报「String[] 无法转换为 String」这种指错方向的信息。
 * 与仓库内既有写法（{@code ImPushStatsController}）保持一致，直接内联字面量。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/stat")
@RequiredArgsConstructor
public class StatController {

    private final OrderStatApplicationService orderStatService;

    /**
     * 部门统计（区间实时聚合）。
     *
     * @param dateFrom 起始日期，可空（默认近 30 天）
     * @param dateTo   结束日期，可空（默认今天）
     * @param date     兼容旧的单日入参，等价于 dateFrom = dateTo
     * @param bizForm  业务形态筛选，可空
     * @param deptId   指定部门，可空
     * @return 部门统计行
     */
    @SaCheckPermission(value = {"reservation:stat:query", "reservation:bi:view"}, mode = SaMode.OR)
    @GetMapping("/dept")
    public R<List<DeptStatVO>> dept(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String bizForm,
            @RequestParam(required = false) Long deptId) {
        // 单日/区间两种入参都收：date 等价于 dateFrom=dateTo。
        // 保留这个兼容分支是因为前端历史版本只传 date，去掉会让老页面直接 400
        LocalDate from = dateFrom != null ? dateFrom : date;
        LocalDate to = dateTo != null ? dateTo : date;
        return R.ok(orderStatService.deptStat(from, to, bizForm, deptId));
    }

    /**
     * 部门统计导出（CSV，Excel 直接打开）。
     * 20261007-chenweihua：不引 POI（xlsx 依赖重、且只需一维表），
     * CSV 加 UTF-8 BOM 保证 Excel 打开中文不乱码。导出的行集与 /dept 完全一致
     * （同一个服务同一次口径），否则「页面看到的」与「导出的」会对不上。
     *
     * @param dateFrom 起始日期，可空
     * @param dateTo   结束日期，可空
     * @param date     兼容旧的单日入参
     * @param bizForm  业务形态筛选，可空
     * @param deptId   指定部门，可空
     * @return CSV 文件流
     */
    @SaCheckPermission(value = {"reservation:stat:export", "reservation:bi:view"}, mode = SaMode.OR)
    @GetMapping("/export")
    public org.springframework.http.ResponseEntity<byte[]> export(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String bizForm,
            @RequestParam(required = false) Long deptId) {
        LocalDate from = dateFrom != null ? dateFrom : date;
        LocalDate to = dateTo != null ? dateTo : date;
        List<DeptStatVO> rows = orderStatService.deptStat(from, to, bizForm, deptId);

        StringBuilder csv = new StringBuilder("\uFEFF部门ID,部门名称,预约量,已完成,完成率,已取消,爽约,平均评分\n");
        for (DeptStatVO r : rows) {
            csv.append(r.getDeptId() == null ? "" : r.getDeptId()).append(',')
                .append(csvCell(r.getDeptName())).append(',')
                .append(nullSafe(r.getTotal())).append(',')
                .append(nullSafe(r.getCompleted())).append(',')
                .append(rateText(r.getCompleteRate())).append(',')
                .append(nullSafe(r.getCancelled())).append(',')
                .append(nullSafe(r.getNoshow())).append(',')
                .append(r.getAvgScore() == null ? "" : r.getAvgScore()).append('\n');
        }
        // 文件名带区间与形态：运营一天导多次时，下载目录里不会出现一堆同名 stat.csv
        String suffix = (from == null ? "all" : from.toString()) + "_" + (to == null ? "all" : to.toString());
        return org.springframework.http.ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=stat-" + suffix + ".csv")
            .contentType(org.springframework.http.MediaType.parseMediaType("text/csv;charset=UTF-8"))
            .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** 空值统一输出 0：导出表里出现空白单元格会让 Excel 求和直接跳过该行 */
    private static String nullSafe(Long v) {
        return v == null ? "0" : v.toString();
    }

    /** 完成率按百分比文本输出；null 表示区间内一单都没有，与「0%」含义不同故留空 */
    private static String rateText(Double rate) {
        return rate == null ? "" : Math.round(rate * 10000d) / 100d + "%";
    }

    /** CSV 单元格转义：含逗号/引号/换行时加引号 */
    private static String csvCell(String v) {
        if (v == null) {
            return "";
        }
        return v.contains(",") || v.contains("\"") || v.contains("\n")
            ? '"' + v.replace("\"", "\"\"") + '"' : v;
    }
}
