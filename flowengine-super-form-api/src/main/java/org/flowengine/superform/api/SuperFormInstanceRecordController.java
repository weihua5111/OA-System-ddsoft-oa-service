package org.flowengine.superform.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.superform.application.SuperFormCollaborationService;
import org.flowengine.superform.application.SuperFormInstanceApplicationService;
import org.flowengine.superform.application.record.SuperFormRecordQueryService;
import org.flowengine.superform.application.record.SuperFormRecordWriteService;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 超级表单业务记录 tab 的 REST 接口
 * <p>
 * 任务/目标/日程/信息四类 tab 共用一套路径，按 bizType 分派。
 * 统一路径而不是四个各写一套：前端一个 api 文件就能覆盖四类 tab，
 * 且四类的出参结构本来就统一成了 {rows, total}。
 * <p>
 * 数据隔离口径：只返回在本实例下新建的记录（由关联表保证），系统里原有的记录不出现。
 *
 * 20261108-chenweihua：新增超级表单业务记录 tab 接口。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/superform/instance/{instanceId}/record")
public class SuperFormInstanceRecordController {

    /** 列过滤参数前缀（filter_<列名>） */
    private static final String FILTER_PREFIX = "filter_";

    private final SuperFormInstanceApplicationService instanceService;
    private final SuperFormRecordQueryService recordQueryService;
    private final SuperFormRecordWriteService recordWriteService;
    private final SuperFormCollaborationService collaborationService;

    /**
     * 列表分页（bizType：task/schedule/goal/info）
     * <p>
     * 20261108-chenweihua：查询参数用整包接收，是因为各 tab 复用了各业务域原页面的查询条，
     * 条件字段不固定（任务有状态/优先级/负责人/仅逾期/仅阻塞，目标有周期/负责人……）。
     * 过滤条件统一以 {@code filter_<列名>} 形式传，后端按列白名单翻译成 SQL，
     * 白名单外的 key 会被直接忽略，不会拼进 SQL。
     */
    @GetMapping("/page")
    public R<Map<String, Object>> page(@PathVariable String instanceId,
                                       @RequestParam Map<String, String> allParams) {
        Long instanceIdValue = parseIdSafely(instanceId);
        if (instanceIdValue == null) {
            return R.fail("实例ID格式错误");
        }
        instanceService.requireInstance(instanceIdValue);
        String bizType = allParams.get("bizType");
        if (bizType == null || bizType.isBlank()) {
            return R.fail("业务类型不能为空");
        }
        // 20261108-chenweihua：协作人只能看自己创建的记录（口径集中在协作服务里判定）
        boolean onlyMine = Boolean.TRUE.equals(
                collaborationService.permissions(instanceService.requireInstance(instanceIdValue)).get("onlyOwnData"));
        Map<String, Object> result = recordQueryService.page(instanceIdValue, bizType,
                parseInt(allParams.get("page"), 1), parseInt(allParams.get("limit"), 20),
                allParams.get("keyword"), collectFilters(allParams), onlyMine);
        return R.ok(result);
    }

    /** 挑出 {@code filter_xxx} 参数，去掉前缀后作为列过滤条件 */
    private Map<String, String> collectFilters(Map<String, String> allParams) {
        Map<String, String> filters = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : allParams.entrySet()) {
            String key = entry.getKey();
            if (key == null || !key.startsWith(FILTER_PREFIX)) {
                continue;
            }
            String name = key.substring(FILTER_PREFIX.length());
            String value = entry.getValue();
            if (!name.isBlank() && value != null && !value.isBlank()) {
                filters.put(name, value);
            }
        }
        return filters;
    }

    /** 解析整数参数，非法值回退默认值 */
    private int parseInt(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 新建记录
     * <p>
     * 请求体：{bizType, data:{...}}，data 的字段名与各域既有接口一致。
     */
    @PostMapping
    public R<String> add(@PathVariable String instanceId, @RequestBody Map<String, Object> body) {
        Long instanceIdValue = parseIdSafely(instanceId);
        if (instanceIdValue == null) {
            return R.fail("实例ID格式错误");
        }
        SuperFormInstance instance = instanceService.requireInstance(instanceIdValue);
        if (body == null) {
            return R.fail("请求体不能为空");
        }
        String bizType = str(body.get("bizType"));
        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) body.get("data");
        // 20261109-chenweihua：新建记录也要校验权限（之前只校验实例存在，等于谁都能往别人实例里挂数据）
        collaborationService.requireRowCreatable(instance);
        String bizId = recordWriteService.create(instanceIdValue, bizType, data);
        // 双参重载：R.ok(String) 那个重载只设 msg，data 会是 null
        return R.ok("新增成功", bizId);
    }

    /**
     * 批量解除记录与实例的关联（逗号分隔的 bizId）
     * <p>
     * 只删关联，业务记录本身保留——在实例里移除一条任务，不等于这个任务该从系统里消失。
     */
    @DeleteMapping("/{bizType}/{bizIds}")
    public R<Integer> remove(@PathVariable String instanceId, @PathVariable String bizType,
                             @PathVariable String bizIds) {
        Long instanceIdValue = parseIdSafely(instanceId);
        if (instanceIdValue == null) {
            return R.fail("实例ID格式错误");
        }
        SuperFormInstance instance = instanceService.requireInstance(instanceIdValue);
        List<String> ids = Arrays.stream(bizIds.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        if (ids.isEmpty()) {
            return R.fail("请选择要删除的记录");
        }
        // 20261109-chenweihua：解除关联前校验归属（协作人只能摘自己挂的记录）
        for (String bizId : ids) {
            collaborationService.requireRowWritable(instance,
                    recordWriteService.creatorOf(instanceIdValue, bizType, bizId));
        }
        int deleted = recordWriteService.delete(instanceIdValue, bizType, ids);
        return R.ok(deleted);
    }

    /**
     * 把一条已存在的业务记录挂到本实例下。
     * <p>
     * 20261108-chenweihua：实例 tab 的「新建」复用各业务域原页面的表单，
     * 表单保存成功才知道业务记录 ID，所以这里提供「只登记关联、不新建业务记录」的入口。
     */
    @PostMapping("/link")
    public R<String> link(@PathVariable String instanceId, @RequestBody Map<String, Object> body) {
        Long instanceIdValue = parseIdSafely(instanceId);
        if (instanceIdValue == null) {
            return R.fail("实例ID格式错误");
        }
        SuperFormInstance instance = instanceService.requireInstance(instanceIdValue);
        if (body == null) {
            return R.fail("请求体不能为空");
        }
        String bizType = str(body.get("bizType"));
        String bizId = str(body.get("bizId"));
        if (bizType == null || bizType.isBlank()) {
            return R.fail("业务类型不能为空");
        }
        if (bizId == null || bizId.isBlank()) {
            return R.fail("业务记录ID不能为空");
        }
        // 20261109-chenweihua：挂记录也要校验权限（与新建记录同一口径）
        collaborationService.requireRowCreatable(instance);
        recordWriteService.link(instanceIdValue, bizType, bizId);
        return R.ok("关联成功", bizId);
    }

    /** 安全解析单个 String ID 为 Long */
    private Long parseIdSafely(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }
}
