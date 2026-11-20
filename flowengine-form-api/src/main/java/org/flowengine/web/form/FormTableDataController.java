package org.flowengine.web.form;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.form.service.FormTableDataApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表格数据 Controller
 * 迁移自 jeespring-formdesign/FormTableDataController.java
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/tableData")
public class FormTableDataController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormTableDataController.class);

    private final FormTableDataApplicationService formTableDataService;

    /**
     * 20260328-陈伟华-打开表格关联的表单
     */
    @GetMapping("/openTableForm")
    public R<Map<String, Object>> openTableForm(
            @RequestParam Integer formId,
            @RequestParam(required = false) String dataId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = formTableDataService.openTableForm(formId, dataId, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("打开表单失败", e);
            return R.fail("打开失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-保存表格数据
     */
    @PostMapping("/save")
    public R<String> save(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Integer formId = params.get("formId") != null ? Integer.parseInt(params.get("formId").toString()) : null;
            String dataId = params.get("dataId") != null ? params.get("dataId").toString() : null;
            String dataJson = params.get("dataJson") != null ? params.get("dataJson").toString() : null;
            String approvalUserId = params.get("approvalUserId") != null ? params.get("approvalUserId").toString() : null;
            String copyToUserId = params.get("copyToUserId") != null ? params.get("copyToUserId").toString() : null;
            
            org.flowengine.common.core.domain.R<String> result = formTableDataService.saveData(userId, formId, dataId, dataJson, approvalUserId, copyToUserId);
            if (result != null && result.getData() != null) {
                return R.ok("保存成功", result.getData());
            }
            return R.fail("保存失败");
        } catch (Exception e) {
            log.error("保存数据失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除表格数据
     */
    @DeleteMapping("/delete")
    public R<Void> delete(@RequestParam String id) {
        try {
            String userId = LoginHelper.getUserIdStr();
            boolean result = formTableDataService.deleteData(null, id);
            if (result) {
                return R.ok();
            } else {
                return R.fail("删除失败");
            }
        } catch (Exception e) {
            log.error("删除数据失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查询表格数据列表
     */
    @GetMapping("/findList")
    public R<List<Map<String, Object>>> findList(
            @RequestParam Integer formId,
            @RequestParam(required = false) String queryParam,
            @RequestParam(required = false, defaultValue = "1") String type,
            @RequestParam(required = false, defaultValue = "create_date desc") String order) {
        try {
            List<Map<String, Object>> result = formTableDataService.findList(formId, queryParam, type, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-分页查询表格数据
     */
    @GetMapping("/findPage")
    public R<Map<String, Object>> findPage(
            @RequestParam Integer formId,
            @RequestParam(required = false) String queryParam,
            @RequestParam(required = false, defaultValue = "1") String type,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false, defaultValue = "create_date desc") String order) {
        try {
            Map<String, Object> result = formTableDataService.findPage(formId, queryParam, type, pageNo, pageSize, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("分页查询失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取用户任务数量
     */
    @GetMapping("/getUserTaskNum")
    public R<Map<String, Integer>> getUserTaskNum(
            @RequestParam Integer formId,
            @RequestParam(required = false, defaultValue = "1") String type) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Integer> result = formTableDataService.getUserTaskNum(userId, formId, Integer.parseInt(type));
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取任务数量失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取当前审批人
     */
    @GetMapping("/getApproverUser")
    public R<List<Map<String, Object>>> getApproverUser(
            @RequestParam(required = false) Integer formId,
            @RequestParam String dataId) {
        try {
            List<Map<String, Object>> result = formTableDataService.getApproverUser(dataId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取审批人失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取操作日志列表
     */
    @GetMapping("/getFormTableUserLogList")
    public R<Map<String, Object>> getFormTableUserLogList(
            @RequestParam(required = false) Integer formId,
            @RequestParam String dataId,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(defaultValue = "") String orderby) {
        try {
            Map<String, Object> result = formTableDataService.getFormTableUserLogList(formId, dataId, pageNo, pageSize, orderby);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取操作日志失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取申请信息
     */
    @GetMapping("/getApplyInfo")
    public R<Map<String, Object>> getApplyInfo(@RequestParam String dataId) {
        try {
            Map<String, Object> result = formTableDataService.getApplyInfo(dataId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取申请信息失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取所有表格信息
     *
     * <p>20261117：type 兼容旧调用方缺失参数。旧前端取值 1=全部、2=我发起的、3=我待办的、
     * 4=抄送我的、5=我已办理的；缺失时按 1（全部）处理，避免 MissingServletRequestParameterException
     * 落到全局兜底后变成一条 ERROR 日志。</p>
     */
    @GetMapping("/getAllTableInfo")
    public R<Map<String, Object>> getAllTableInfo(
            @RequestParam(defaultValue = "1") Integer type,
            @RequestParam(defaultValue = "-1") Integer pageNo,
            @RequestParam(defaultValue = "-1") Integer pageSize) {
        try {
            Map<String, Object> result = formTableDataService.getAllTableInfo(type, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取表格信息失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取所有表格总数
     */
    @GetMapping("/getAllTableTotalNum")
    public R<Map<String, Object>> getAllTableTotalNum() {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = formTableDataService.getAllTableTotalNum(userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取表格总数失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取表格详情页参数
     */
    @GetMapping("/getAllTableDetailsParameter")
    public R<Map<String, Object>> getAllTableDetailsParameter(@RequestParam Integer formId) {
        try {
            Map<String, Object> result = formTableDataService.getAllTableDetailsParameter(formId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取详情参数失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-打开APP表单
     */
    @GetMapping("/openAppForm")
    public R<String> openAppForm(
            @RequestParam Integer formId,
            @RequestParam(required = false) String dataId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String result = formTableDataService.openAppForm(formId, dataId, userId);
            return R.ok("获取成功", result);
        } catch (Exception e) {
            log.error("打开APP表单失败", e);
            return R.fail("打开失败：" + e.getMessage());
        }
    }
}
