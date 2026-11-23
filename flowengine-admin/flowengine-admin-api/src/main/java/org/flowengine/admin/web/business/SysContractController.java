package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.business.dto.SysContractFormBo;
import org.flowengine.admin.application.business.service.SysContractAppService;
import org.flowengine.admin.application.business.vo.SysContractDetailVo;
import org.flowengine.admin.application.business.vo.SysContractExportVo;
import org.flowengine.admin.application.business.vo.SysContractImportVo;
import org.flowengine.admin.application.business.vo.SysContractStatVo;
import org.flowengine.admin.application.business.vo.SysContractUploadVo;
import org.flowengine.admin.domain.model.business.entity.SysContractPlan;
import org.flowengine.admin.domain.model.business.query.SysContractQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.excel.utils.ExcelUtil;
import org.flowengine.common.result.PageResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 合同管理
 *
 * <p>20261104-chenweihua 说明：</p>
 * <ul>
 *   <li>原实现依赖的 {@code SysContractService} 在本仓不存在（全仓 0 命中），端点也只在
 *       {@code /fe/business/contract} 下，而前端 {@code api.ts} 全部打
 *       {@code /system/contract}，等于合同模块没有后端。这里改为直接编排
 *       {@link SysContractAppService}，路径与前端口径对齐；
 *       旧的 {@code /fe/business/contract/*} 经审计是零调用端点，不再保留。</li>
 *   <li>权限串取库里实际存在的 {@code oa:contract:*}（sys_menu 只有这套，
 *       老代码里的 {@code system:contract:*} 一条都没注册，写上只会全部 403）。</li>
 *   <li>所有带 ID 的路径都加数字正则：{@code /statistics}、{@code /generateNo}、
 *       {@code /paymentPlan} 这些字面量路径与 {@code /{id}} 同层，
 *       不加约束就依赖 MVC 的「字面量优先」排序，一旦有人补个 {@code /{id}} 分支就会被吃掉。</li>
 *   <li>这里只做参数绑定与结果包装，业务规则、事务、子表覆盖全在 AppService，控制器不写第二遍。</li>
 * </ul>
 */
@Validated
@RestController
@RequestMapping("/system/contract")
@RequiredArgsConstructor
public class SysContractController {

    /** 导出文件名（不含扩展名，ExcelUtil 会拼时间戳） */
    private static final String EXPORT_SHEET = "合同数据";

    /** 模板文件名 */
    private static final String TEMPLATE_SHEET = "合同导入模板";

    private final SysContractAppService contractService;

    // ==================== 查询 ====================

    /**
     * 分页列表。
     * 查询条件由 Spring 按属性名从 query string 绑定到 {@link SysContractQuery}，
     * 字段名与前端 api.ts 逐一对应，所以这里不用逐个 @RequestParam 罗列。
     */
    @SaCheckPermission("oa:contract:list")
    @GetMapping("/list")
    public R<PageResult<SysContractDetailVo>> list(SysContractQuery query) {
        return R.ok(contractService.pageDetails(query));
    }

    /** 合同详情（主表 + 参与人/附件/收付款计划/子合同） */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/{id:\\d+}")
    public R<SysContractDetailVo> detail(@PathVariable Long id) {
        return R.ok(contractService.getDetail(id));
    }

    /** 新增页打开时就取号，因此不挂 add 权限，否则表单初始化为 403 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/generateNo")
    public R<String> generateNo() {
        return R.ok("生成成功", contractService.generateContractNo());
    }

    // ==================== 增删改 ====================

    /** 新增合同（明细随表单一起提交），返回新主键供前端跳转详情 */
    @SaCheckPermission("oa:contract:add")
    @PostMapping
    public R<Long> add(@Validated @RequestBody SysContractFormBo bo) {
        return R.ok("保存成功", contractService.saveContract(bo));
    }

    /** 修改合同（明细整体覆盖：提交哪段覆盖哪段，不提交的段保持原样） */
    @SaCheckPermission("oa:contract:edit")
    @PutMapping
    public R<Void> edit(@Validated @RequestBody SysContractFormBo bo) {
        contractService.updateContract(bo);
        return R.ok();
    }

    /**
     * 删除合同，单条与批量共用一个入口（前端 batchDeleteContract 传的就是逗号串）。
     * 逻辑删除主表并级联清理参与人/附件/计划三张子表。
     */
    @SaCheckPermission("oa:contract:remove")
    @DeleteMapping("/{ids:[0-9,]+}")
    public R<Void> remove(@PathVariable List<Long> ids) {
        contractService.removeByIds(ids);
        return R.ok();
    }

    // ==================== 统计 ====================

    /** 合同首页卡片与概览 */
    @SaCheckPermission("oa:contract:list")
    @GetMapping("/statistics")
    public R<SysContractStatVo.DashboardVo> statistics() {
        return R.ok(contractService.dashboard());
    }

    /** 按季度的收付金额，quarter 为空取当前季度 */
    @SaCheckPermission("oa:contract:list")
    @GetMapping("/statistics/price")
    public R<SysContractStatVo.SummaryVo> price(@RequestParam(required = false) Integer quarter) {
        return R.ok(contractService.statistics(quarter));
    }

    /** 年度合同量（12 个月补零） */
    @SaCheckPermission("oa:contract:list")
    @GetMapping("/statistics/yearCount")
    public R<SysContractStatVo.YearCountVo> yearCount(@RequestParam(required = false) Integer year) {
        return R.ok(contractService.yearCount(year));
    }

    /** 合同健康度分布 */
    @SaCheckPermission("oa:contract:list")
    @GetMapping("/statistics/health")
    public R<List<SysContractStatVo.HealthItemVo>> health(@RequestParam(required = false) Integer year) {
        return R.ok(contractService.health(year));
    }

    /** 列表页状态卡片（6 档全出） */
    @SaCheckPermission("oa:contract:list")
    @GetMapping("/statistics/status")
    public R<List<SysContractStatVo.StatusItemVo>> statusStatistics() {
        return R.ok(contractService.statusStatistics());
    }

    // ==================== 收付款计划 ====================

    /** 某合同的全部计划，按批次升序 */
    @SaCheckPermission("oa:contract:query")
    @GetMapping("/paymentPlan/{contractId:\\d+}")
    public R<List<SysContractPlan>> listPlans(@PathVariable Long contractId) {
        return R.ok(contractService.listPlans(contractId));
    }

    /**
     * 保存单条计划：付款计划页逐行编辑，一次只提交当前这一行。
     * 入参带 id 改该行，不带 id 追加一期。
     */
    @SaCheckPermission("oa:contract:edit")
    @PostMapping("/paymentPlan/{contractId:\\d+}")
    public R<Void> savePlan(@PathVariable Long contractId,
                            @RequestBody SysContractFormBo.PlanItem item) {
        contractService.savePlan(contractId, item);
        return R.ok();
    }

    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/paymentPlan/{id:\\d+}")
    public R<Void> removePlan(@PathVariable Long id) {
        contractService.removePlan(id);
        return R.ok();
    }

    // ==================== 附件 ====================

    /**
     * 上传附件：只落盘并返回可访问地址，附件记录随合同表单保存才入库。
     * direName 是前端固定传的模块名，服务端按合同模块写死目录，不采信该入参，避免任意目录写入。
     */
    @SaCheckPermission("oa:contract:add")
    @PostMapping("/file/upload")
    public R<SysContractUploadVo> uploadFile(@RequestParam String fileName,
                                             @RequestParam String fileHref,
                                             @RequestParam(required = false) Long contractId) {
        return R.ok(contractService.registerFile(fileName, fileHref, contractId));
    }

    /** 删除附件记录（前端对未保存的临时附件也会调用，服务端查不到即静默成功） */
    @SaCheckPermission("oa:contract:edit")
    @DeleteMapping("/file/{fileId:\\d+}")
    public R<Void> deleteFile(@PathVariable Long fileId) {
        contractService.deleteFile(fileId);
        return R.ok();
    }

    // ==================== 导入导出 ====================

    /**
     * 按当前筛选条件导出，与列表同一套口径。
     *
     * 20261104-chenweihua 用 POST + 表单参数而非 GET：前端全站导出统一走
     * useDownload().download()（src/hooks/business/download.ts），它只发
     * application/x-www-form-urlencoded 的请求体，与 SysUserController.export 同形；
     * 声明成 GET 会得到一个 405，而筛选条件一多还会顶破 URL 长度限制。
     * query 不加 @RequestBody：表单参数按属性名绑定，与 RuoYi 侧保持一致。
     */
    @SaCheckPermission("oa:contract:list")
    @PostMapping("/export")
    public void export(SysContractQuery query, HttpServletResponse response) {
        List<SysContractExportVo> rows = contractService.exportContracts(query);
        ExcelUtil.exportExcel(rows, EXPORT_SHEET, SysContractExportVo.class, response);
    }

    /** 下载导入模板（表头 + 一行空值）：与 /export 同理用 POST，供 useDownload().download() 调用 */
    @SaCheckPermission("oa:contract:add")
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response) {
        ExcelUtil.exportExcel(contractService.exportTemplateRows(), TEMPLATE_SHEET,
            SysContractImportVo.class, response);
    }

    /**
     * 导入合同。
     * updateSupport=true 时编号已存在则更新，false 时报错；任何一行校验不通过整批不落库。
     */
    @SaCheckPermission("oa:contract:add")
    @PostMapping("/importData")
    public R<String> importData(@RequestParam("file") MultipartFile file,
                                @RequestParam(defaultValue = "false") boolean updateSupport) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("请选择要导入的文件");
        }
        List<SysContractImportVo> rows;
        try {
            rows = ExcelUtil.importExcel(file.getInputStream(), SysContractImportVo.class);
        } catch (IOException e) {
            throw new ServiceException("导入文件读取失败");
        }
        return R.ok("操作成功", contractService.importContracts(rows, updateSupport));
    }
}
