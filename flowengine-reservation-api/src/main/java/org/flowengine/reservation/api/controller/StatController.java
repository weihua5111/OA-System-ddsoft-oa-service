package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.DeptStatVO;
import org.flowengine.reservation.application.service.OrderStatApplicationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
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
     * 部门统计导出（真 xlsx）。
     *
     * <p><b>20261007-chenweihua：为什么从 CSV 改成 xlsx</b>
     * 原实现输出 text/csv + UTF-8 BOM，理由是「不引POI」。这个前提不成立：
     * 根 pom 早已统一管理 {@code easyexcel.version}，仓库内7 个模块在用，POI 也已在本地仓库。
     * CSV 虽能被 Excel 打开，但丢掉了列宽自适应、数字格式与二次统计能力——
     * 而这个接口的用途恰恰是运营拿去做透视。手册 §5P4-33 写的就是「Excel 导出」。
     * 导出行集与 /dept 完全一致（同一个服务同一次口径），否则「页面看到的」与「导出的」对不上。
     *
     * <p><b>为什么用 POST 而不是 GET</b>：前端统一走 {@code useDownload().download(url, params, filename)}，
     * 该封装固定发 POST + {@code application/x-www-form-urlencoded}
     * （见 {@code src/hooks/business/download.ts}，全项目 7 个业务导出统一走它）。
     * GET 的话前端只能自己 {@code fetch} + 手搓 {@code <a download>}，
     * 丢掉全局 loading、统一错误提示与 StreamSaver 流式下载 —— 旧实现正是这样绕开的。
     * 仓库内既有导出端点（{@code PersonnelController#employee/export}）也是 POST。
     *
     * @param dateFrom 起始日期，可空
     * @param dateTo   结束日期，可空
     * @param date     兼容旧的单日入参
     * @param bizForm  业务形态筛选，可空
     * @param deptId   指定部门，可空
     * @return xlsx 文件流
     */
    @SaCheckPermission(value = {"reservation:stat:export", "reservation:bi:view"}, mode = SaMode.OR)
    @PostMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String bizForm,
            @RequestParam(required = false) Long deptId) {
        LocalDate from = dateFrom != null ? dateFrom : date;
        LocalDate to = dateTo != null ? dateTo : date;
        List<DeptStatVO> rows = orderStatService.deptStat(from, to, bizForm, deptId);

        // 表头用两行 List 表示：EasyExcel 的 List<List<String>> 外层是列、内层是表头行。
        // 这里一维表只需一行表头，故每个元素写成单元素 List。
        List<List<String>> head = new ArrayList<>();
        for (String title : List.of("部门ID", "部门名称", "预约量", "已完成", "完成率", "已取消", "爽约", "平均评分")) {
            head.add(List.of(title));
        }
        // 数据行同样按列存：EasyExcel 按「列」而不是按「行」写入，给错维度会导出成一列多行
        List<List<Object>> body = new ArrayList<>(rows.size());
        for (DeptStatVO r : rows) {
            List<Object> row = new ArrayList<>(8);
            row.add(r.getDeptId());
            row.add(r.getDeptName());
            row.add(nullSafe(r.getTotal()));
            row.add(nullSafe(r.getCompleted()));
            row.add(rateText(r.getCompleteRate()));
            row.add(nullSafe(r.getCancelled()));
            row.add(nullSafe(r.getNoshow()));
            row.add(r.getAvgScore() == null ? "" : r.getAvgScore());
            body.add(row);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ExcelWriter writer = EasyExcel.write(out).build()) {
            WriteSheet sheet = EasyExcel.writerSheet("部门统计").head(head).build();
            writer.write(body, sheet);
        } catch (Exception e) {
            // ByteArrayOutputStream 理论上不抛，且 ExcelWriter close() 抛的 IOException
            // 无法被 try-with-resources 的 catch 捕获（catch 只覆盖 try 体）；
            // 用 Exception 兜底：走到这里说明 EasyExcel 内部出了不可预期的问题，直接抛出让全局异常处理接管
            log.error("[预约统计] 生成 xlsx 失败 from={} to={} bizForm={}", from, to, bizForm, e);
            throw new ServiceException("导出失败，请稍后重试");
        }

        // 文件名带区间与形态：运营一天导多次时，下载目录里不会出现一堆同名文件。
        // RFC 5987 的 filename* 才能带中文名，这里文件名保持 ASCII，中文放 sheet 名即可。
        String suffix = (from == null ? "all" : from.toString()) + "_" + (to == null ? "all" : to.toString());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=stat-" + suffix + ".xlsx")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(out.toByteArray());
    }

    /** 空值统一输出 0：导出表里出现空白单元格会让 Excel 求和直接跳过该行 */
    private static Long nullSafe(Long v) {
        return v == null ? 0L : v;
    }

    /** 完成率按百分比文本输出；null 表示区间内一单都没有，与「0%」含义不同故留空 */
    private static String rateText(Double rate) {
        return rate == null ? "" : Math.round(rate * 10000d) / 100d + "%";
    }
}
