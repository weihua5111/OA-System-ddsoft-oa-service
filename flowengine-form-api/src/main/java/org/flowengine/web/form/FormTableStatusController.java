package org.flowengine.web.form;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.service.FormDesignApplicationService;
import org.flowengine.common.core.domain.R;
import org.flowengine.form.application.formdata.FormTableSyncStatusService;
import org.flowengine.form.application.formdata.dto.TableSyncStatusVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 物理表同步状态查询 Controller
 *
 * <p><b>存在的理由</b>：建表是异步的，前端点「保存」后需要知道
 * 「正在新建 / 创建成功 / 失败但数据安全」。原实现失败只打 WARN，用户完全无感。</p>
 *
 * <p><b>前后端联调冻结契约</b>，前端可直接按此开发：
 * <ul>
 *   <li>{@code GET /formdata/table/status/{formKey}/{version}}</li>
 *   <li>{@code GET /formdata/table/status/batch?formKeys=fd_1,fd_2&version=1}</li>
 * </ul>
 *
 * <p>返回体统一为 {@code R<T>}：{@code {code, msg, data}}。
 * 注意本模块用的是 {@code org.flowengine.common.core.domain.R}，
 * <b>不是</b> {@code common.result.R}（后者是 flowengine-database 用的）。</p>
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/formdata/table/status")
@SaCheckLogin
public class FormTableStatusController {

    private final FormTableSyncStatusService tableSyncStatusService;

    /**
     * 批量查询时 formKeys 的长度上限
     *
     * <p>为什么要限：入参是逗号分隔字符串，无上限时
     * {@code ?formKeys=...} 传几万个会拼出超长 SQL。
     * 前端列表页分页 20~100 条，200 足够富余。</p>
     */
    private static final int MAX_BATCH_KEYS = 200;

    /**
     * 查询单个版本的物理表同步状态
     *
     * <p>前端轮询入口。轮询终止条件：{@code status} 为
     * SUCCESS / FAILED / NOT_REQUIRED 之一，或 {@code inProgress=false}。</p>
     *
     * <p><b>返回 null 的含义</b>：该 (formKey, version) 从未触发过建表。
     * 这<b>不是错误</b>（例如纯草稿从没保存过），前端应按「尚未开始」处理，
     * 不弹错误提示。</p>
     */
    @GetMapping("/{formKey}/{version}")
    public R<TableSyncStatusVO> getStatus(@PathVariable String formKey,
                                           @PathVariable Integer version) {
        try {
            TableSyncStatusVO vo = tableSyncStatusService.getStatus(formKey, version);
            if (vo == null) {
                // 用 ok(null) 而不是 fail —— 「没有记录」是正常状态，不是错误。
                // 与 MEMORY 里「R.ok(null) = 不存在须先守卫」呼应：
                //     这里前端契约明确「null = 尚未开始」，故不抛异常。
                return R.ok(null);
            }
            return R.ok(vo);
        } catch (Exception e) {
            log.error("查询物理表同步状态失败: formKey={}, version={}", formKey, version, e);
            return R.fail("查询物理表同步状态失败: " + e.getMessage());
        }
    }

    /**
     * 批量查询（表单列表页用）
     *
     * <p>返回 {@code data} 为对象，key 是 formKey，value 是状态对象。
     * 没有记录的 formKey <b>不会</b>出现在结果里 —— 前端用
     * {@code getOrDefault(formKey, null)} 即可。</p>
     */
    @GetMapping("/batch")
    public R<Map<String, TableSyncStatusVO>> getStatusBatch(
            @RequestParam String formKeys,
            @RequestParam Integer version) {
        try {
            List<String> keys = Arrays.stream(formKeys.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .limit(MAX_BATCH_KEYS)
                    .toList();

            if (keys.isEmpty()) {
                return R.ok(new LinkedHashMap<>());
            }
            Map<String, TableSyncStatusVO> result = tableSyncStatusService.getStatusBatch(keys, version);
            return R.ok(result);
        } catch (Exception e) {
            log.error("批量查询物理表同步状态失败: formKeys={}, version={}", formKeys, version, e);
            return R.fail("批量查询物理表同步状态失败: " + e.getMessage());
        }
    }

    /**
     * 便捷接口：按 formId 查（前端设计器页最常用的入参就是 formId）
     *
     * <p><b>为什么加这个</b>：设计器页面手里只有 {@code formId}（URL 参数），
     * 让他自己拼 {@code "fd_" + formId} 是重复推导，容易出错。
     * 后端已经有 formKey 生成规则，多提供一层薄封装成本极低。</p>
     */
    @GetMapping("/by-form-id/{formId}/{version}")
    public R<TableSyncStatusVO> getStatusByFormId(@PathVariable Integer formId,
                                                   @PathVariable Integer version) {
        // formKey 生成规则：fd_ + formId（与 FormDesignApplicationService.ensurePhysicalTableAsync 一致）
        String formKey = "fd_" + formId;
        return getStatus(formKey, version);
    }
}
