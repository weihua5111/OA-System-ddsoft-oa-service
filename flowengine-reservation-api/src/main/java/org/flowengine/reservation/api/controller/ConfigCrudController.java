package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.application.service.AssetApplicationService;
import org.flowengine.reservation.application.service.CatalogApplicationService;
import org.flowengine.reservation.application.service.FaultCodeKbApplicationService;
import org.flowengine.reservation.application.service.MaintPlanApplicationService;
import org.flowengine.reservation.application.service.PartApplicationService;
import org.flowengine.reservation.application.service.ResourceApplicationService;
import org.flowengine.reservation.application.service.ScheduleConfigApplicationService;
import org.flowengine.reservation.application.service.SceneApplicationService;
import org.flowengine.reservation.application.service.ServiceAreaApplicationService;
import org.flowengine.reservation.application.service.SlaPolicyApplicationService;
import org.flowengine.reservation.application.service.TicketPrioRuleApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvAsset;
import org.flowengine.reservation.domain.entity.FeRsvCatalog;
import org.flowengine.reservation.domain.entity.FeRsvDispatchRule;
import org.flowengine.reservation.domain.entity.FeRsvFaultCode;
import org.flowengine.reservation.domain.entity.FeRsvKb;
import org.flowengine.reservation.domain.entity.FeRsvMaintPlan;
import org.flowengine.reservation.domain.entity.FeRsvPart;
import org.flowengine.reservation.domain.entity.FeRsvResource;
import org.flowengine.reservation.domain.entity.FeRsvScene;
import org.flowengine.reservation.domain.entity.FeRsvServiceArea;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.domain.entity.FeRsvSlotException;
import org.flowengine.reservation.domain.entity.FeRsvSlotRule;
import org.flowengine.reservation.domain.entity.FeRsvTicketPrioRule;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台配置域 CRUD 聚合接口（D-1 补齐）。
 * 20261007-chenweihua：§1.4 冻结的 14 个 admin 端点组此前在后端零挂载，全部 404。
 * P2 已建好多数 application service 与 repository，唯独没有把它们挂到 HTTP 层。
 * 本控制器统一在 {@code /reservation} 下暴露 scene/resource/sla/asset/part/service-area/
 * fault-code(含 tree)/kb/maint-plan/dispatch-rule/slot-rule/slot-exception/prio-rule/catalog
 * 的 page-save-remove，对齐前端 admin.ts 契约。
 *
 * <p><b>权限码约定</b>：沿用既有的 reservation:config:{实体}:{list|add|edit|remove} 形态；
 * 这些码需在角色权限种子数据里登记，否则后台管理员会收到 403（属 P1 权限种子范畴，不在本任务内）。
 *
 * <p><b>分页外壳</b>：所有 page 接口统一返回 PageResultVO（前端 axios 解包 R.data 后读 .rows），
 * 与现有 Portal/ServiceConfig 控制器一致；sla/asset/part 的 service.page 返回裸 IPage，
 * 在此显式用 PageResultVO.of 包装。
 */
@Slf4j
@RestController
@RequestMapping("/reservation")
@RequiredArgsConstructor
public class ConfigCrudController {

    private final SceneApplicationService sceneService;
    private final ResourceApplicationService resourceService;
    private final SlaPolicyApplicationService slaService;
    private final AssetApplicationService assetService;
    private final PartApplicationService partService;
    private final ServiceAreaApplicationService serviceAreaService;
    private final FaultCodeKbApplicationService faultCodeKbService;
    private final ScheduleConfigApplicationService scheduleConfigService;
    private final MaintPlanApplicationService maintPlanService;
    private final TicketPrioRuleApplicationService ticketPrioRuleService;
    private final CatalogApplicationService catalogService;

    // ===== 场景 =====

    @SaCheckPermission("reservation:config:scene:list")
    @GetMapping("/scene/page")
    public R<PageResultVO<FeRsvScene>> scenePage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                @RequestParam(defaultValue = "20") Integer pageSize,
                                                @RequestParam(required = false) String keyword) {
        return R.ok(sceneService.page(pageNum, pageSize, keyword));
    }

    @SaCheckPermission("reservation:config:scene:edit")
    @PostMapping("/scene/save")
    public R<String> sceneSave(@RequestBody FeRsvScene entity) {
        return R.ok(String.valueOf(sceneService.save(entity)));
    }

    @SaCheckPermission("reservation:config:scene:remove")
    @PostMapping("/scene/remove")
    public R<Void> sceneRemove(@RequestBody FeRsvScene entity) {
        sceneService.delete(requireId(entity));
        return R.ok();
    }

    // ===== 资源 =====

    @SaCheckPermission("reservation:config:resource:list")
    @GetMapping("/resource/page")
    public R<PageResultVO<FeRsvResource>> resourcePage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                      @RequestParam(defaultValue = "20") Integer pageSize,
                                                      @RequestParam(required = false) Long serviceId,
                                                      @RequestParam(required = false) String type,
                                                      @RequestParam(required = false) String keyword) {
        return R.ok(resourceService.page(pageNum, pageSize, serviceId, type, keyword));
    }

    @SaCheckPermission("reservation:config:resource:edit")
    @PostMapping("/resource/save")
    public R<String> resourceSave(@RequestBody FeRsvResource entity) {
        return R.ok(String.valueOf(resourceService.save(entity)));
    }

    @SaCheckPermission("reservation:config:resource:remove")
    @PostMapping("/resource/remove")
    public R<Void> resourceRemove(@RequestBody FeRsvResource entity) {
        resourceService.delete(requireId(entity));
        return R.ok();
    }

    // ===== SLA 策略（service.page 返回裸 IPage，需包 PageResultVO） =====

    @SaCheckPermission("reservation:config:sla:list")
    @GetMapping("/sla/page")
    public R<PageResultVO<FeRsvSlaPolicy>> slaPage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                  @RequestParam(defaultValue = "20") Integer pageSize,
                                                  @RequestParam(required = false) Long serviceId,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvSlaPolicy> result = slaService.page(new Page<>(num, size), serviceId, status, keyword);
        return R.ok(PageResultVO.of(result.getRecords(), result.getTotal(), num, size));
    }

    @SaCheckPermission("reservation:config:sla:edit")
    @PostMapping("/sla/save")
    public R<String> slaSave(@RequestBody FeRsvSlaPolicy entity) {
        return R.ok(String.valueOf(slaService.save(entity)));
    }

    @SaCheckPermission("reservation:config:sla:remove")
    @PostMapping("/sla/remove")
    public R<Void> slaRemove(@RequestBody FeRsvSlaPolicy entity) {
        slaService.delete(requireId(entity));
        return R.ok();
    }

    // ===== 资产（service.page 返回裸 IPage，需包 PageResultVO） =====

    @SaCheckPermission("reservation:config:asset:list")
    @GetMapping("/asset/page")
    public R<PageResultVO<FeRsvAsset>> assetPage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                @RequestParam(defaultValue = "20") Integer pageSize,
                                                @RequestParam(required = false) String categoryPath,
                                                @RequestParam(required = false) Long deptId,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvAsset> result = assetService.page(new Page<>(num, size), categoryPath, deptId, status, keyword);
        return R.ok(PageResultVO.of(result.getRecords(), result.getTotal(), num, size));
    }

    @SaCheckPermission("reservation:config:asset:edit")
    @PostMapping("/asset/save")
    public R<String> assetSave(@RequestBody FeRsvAsset entity) {
        return R.ok(String.valueOf(assetService.save(entity)));
    }

    @SaCheckPermission("reservation:config:asset:remove")
    @PostMapping("/asset/remove")
    public R<Void> assetRemove(@RequestBody FeRsvAsset entity) {
        assetService.delete(requireId(entity));
        return R.ok();
    }

    // ===== 配件耗材（service.page 返回裸 IPage，需包 PageResultVO） =====

    @SaCheckPermission("reservation:config:part:list")
    @GetMapping("/part/page")
    public R<PageResultVO<FeRsvPart>> partPage(@RequestParam(defaultValue = "1") Integer pageNum,
                                              @RequestParam(defaultValue = "20") Integer pageSize,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(required = false) String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvPart> result = partService.page(new Page<>(num, size), status, keyword);
        return R.ok(PageResultVO.of(result.getRecords(), result.getTotal(), num, size));
    }

    @SaCheckPermission("reservation:config:part:edit")
    @PostMapping("/part/save")
    public R<String> partSave(@RequestBody FeRsvPart entity) {
        return R.ok(String.valueOf(partService.save(entity)));
    }

    @SaCheckPermission("reservation:config:part:remove")
    @PostMapping("/part/remove")
    public R<Void> partRemove(@RequestBody FeRsvPart entity) {
        partService.delete(requireId(entity));
        return R.ok();
    }

    // ===== 服务范围（地理围栏） =====

    @SaCheckPermission("reservation:config:serviceArea:list")
    @GetMapping("/service-area/page")
    public R<PageResultVO<FeRsvServiceArea>> serviceAreaPage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                            @RequestParam(defaultValue = "20") Integer pageSize,
                                                            @RequestParam(required = false) String keyword) {
        return R.ok(serviceAreaService.page(pageNum, pageSize, keyword));
    }

    @SaCheckPermission("reservation:config:serviceArea:edit")
    @PostMapping("/service-area/save")
    public R<String> serviceAreaSave(@RequestBody FeRsvServiceArea entity) {
        return R.ok(String.valueOf(serviceAreaService.save(entity)));
    }

    @SaCheckPermission("reservation:config:serviceArea:remove")
    @PostMapping("/service-area/remove")
    public R<Void> serviceAreaRemove(@RequestBody FeRsvServiceArea entity) {
        serviceAreaService.delete(requireId(entity));
        return R.ok();
    }

    // ===== 故障分类（树 + 保存 + 删除） =====

    @SaCheckPermission("reservation:config:faultCode:list")
    @GetMapping("/fault-code/tree")
    public R<List<FeRsvFaultCode>> faultCodeTree() {
        return R.ok(faultCodeKbService.listTree());
    }

    @SaCheckPermission("reservation:config:faultCode:edit")
    @PostMapping("/fault-code/save")
    public R<String> faultCodeSave(@RequestBody FeRsvFaultCode entity) {
        return R.ok(String.valueOf(faultCodeKbService.save(entity)));
    }

    @SaCheckPermission("reservation:config:faultCode:remove")
    @PostMapping("/fault-code/remove")
    public R<Void> faultCodeRemove(@RequestBody FeRsvFaultCode entity) {
        faultCodeKbService.delete(requireId(entity));
        return R.ok();
    }

    // ===== 知识库 =====

    @SaCheckPermission("reservation:config:kb:list")
    @GetMapping("/kb/page")
    public R<PageResultVO<FeRsvKb>> kbPage(@RequestParam(defaultValue = "1") Integer pageNum,
                                          @RequestParam(defaultValue = "20") Integer pageSize,
                                          @RequestParam(required = false) String status,
                                          @RequestParam(required = false) String keyword) {
        return R.ok(faultCodeKbService.pageKb(pageNum, pageSize, status, keyword));
    }

    @SaCheckPermission("reservation:config:kb:edit")
    @PostMapping("/kb/save")
    public R<String> kbSave(@RequestBody FeRsvKb entity) {
        return R.ok(String.valueOf(faultCodeKbService.saveKb(entity)));
    }

    @SaCheckPermission("reservation:config:kb:remove")
    @PostMapping("/kb/remove")
    public R<Void> kbRemove(@RequestBody FeRsvKb entity) {
        faultCodeKbService.deleteKb(requireId(entity));
        return R.ok();
    }

    // ===== 巡检维保计划 =====

    @SaCheckPermission("reservation:config:maintPlan:list")
    @GetMapping("/maint-plan/page")
    public R<PageResultVO<FeRsvMaintPlan>> maintPlanPage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                        @RequestParam(defaultValue = "20") Integer pageSize,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) String keyword) {
        return R.ok(maintPlanService.page(pageNum, pageSize, status, keyword));
    }

    @SaCheckPermission("reservation:config:maintPlan:edit")
    @PostMapping("/maint-plan/save")
    public R<String> maintPlanSave(@RequestBody FeRsvMaintPlan entity) {
        return R.ok(String.valueOf(maintPlanService.save(entity)));
    }

    @SaCheckPermission("reservation:config:maintPlan:remove")
    @PostMapping("/maint-plan/remove")
    public R<Void> maintPlanRemove(@RequestBody FeRsvMaintPlan entity) {
        maintPlanService.delete(requireId(entity));
        return R.ok();
    }

    // ===== 派单规则 =====

    @SaCheckPermission("reservation:config:dispatchRule:list")
    @GetMapping("/dispatch-rule/page")
    public R<PageResultVO<FeRsvDispatchRule>> dispatchRulePage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                              @RequestParam(defaultValue = "20") Integer pageSize,
                                                              @RequestParam(required = false) String keyword) {
        return R.ok(scheduleConfigService.pageDispatchRule(pageNum, pageSize, keyword));
    }

    @SaCheckPermission("reservation:config:dispatchRule:edit")
    @PostMapping("/dispatch-rule/save")
    public R<String> dispatchRuleSave(@RequestBody FeRsvDispatchRule entity) {
        return R.ok(String.valueOf(scheduleConfigService.saveDispatchRule(entity)));
    }

    @SaCheckPermission("reservation:config:dispatchRule:remove")
    @PostMapping("/dispatch-rule/remove")
    public R<Void> dispatchRuleRemove(@RequestBody FeRsvDispatchRule entity) {
        scheduleConfigService.deleteDispatchRule(requireId(entity));
        return R.ok();
    }

    // ===== 时段规则 =====

    @SaCheckPermission("reservation:config:slotRule:list")
    @GetMapping("/slot-rule/page")
    public R<PageResultVO<FeRsvSlotRule>> slotRulePage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                      @RequestParam(defaultValue = "20") Integer pageSize,
                                                      @RequestParam(required = false) String keyword) {
        return R.ok(scheduleConfigService.pageSlotRule(pageNum, pageSize, keyword));
    }

    @SaCheckPermission("reservation:config:slotRule:edit")
    @PostMapping("/slot-rule/save")
    public R<String> slotRuleSave(@RequestBody FeRsvSlotRule entity) {
        return R.ok(String.valueOf(scheduleConfigService.saveSlotRule(entity)));
    }

    @SaCheckPermission("reservation:config:slotRule:remove")
    @PostMapping("/slot-rule/remove")
    public R<Void> slotRuleRemove(@RequestBody FeRsvSlotRule entity) {
        scheduleConfigService.deleteSlotRule(requireId(entity));
        return R.ok();
    }

    // ===== 时段例外 =====

    @SaCheckPermission("reservation:config:slotException:list")
    @GetMapping("/slot-exception/page")
    public R<PageResultVO<FeRsvSlotException>> slotExceptionPage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                                @RequestParam(defaultValue = "20") Integer pageSize,
                                                                @RequestParam(required = false) String keyword) {
        return R.ok(scheduleConfigService.pageSlotException(pageNum, pageSize, keyword));
    }

    @SaCheckPermission("reservation:config:slotException:edit")
    @PostMapping("/slot-exception/save")
    public R<String> slotExceptionSave(@RequestBody FeRsvSlotException entity) {
        return R.ok(String.valueOf(scheduleConfigService.saveException(entity)));
    }

    @SaCheckPermission("reservation:config:slotException:remove")
    @PostMapping("/slot-exception/remove")
    public R<Void> slotExceptionRemove(@RequestBody FeRsvSlotException entity) {
        scheduleConfigService.deleteException(requireId(entity));
        return R.ok();
    }

    // ===== 优先级判定规则 =====

    @SaCheckPermission("reservation:config:prioRule:list")
    @GetMapping("/prio-rule/page")
    public R<PageResultVO<FeRsvTicketPrioRule>> prioRulePage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                            @RequestParam(defaultValue = "20") Integer pageSize,
                                                            @RequestParam(required = false) Long serviceId,
                                                            @RequestParam(required = false) String keyword) {
        return R.ok(ticketPrioRuleService.page(pageNum, pageSize, serviceId, keyword));
    }

    @SaCheckPermission("reservation:config:prioRule:edit")
    @PostMapping("/prio-rule/save")
    public R<String> prioRuleSave(@RequestBody FeRsvTicketPrioRule entity) {
        return R.ok(String.valueOf(ticketPrioRuleService.save(entity)));
    }

    @SaCheckPermission("reservation:config:prioRule:remove")
    @PostMapping("/prio-rule/remove")
    public R<Void> prioRuleRemove(@RequestBody FeRsvTicketPrioRule entity) {
        ticketPrioRuleService.delete(requireId(entity));
        return R.ok();
    }

    // ===== 场景配置包 =====

    @SaCheckPermission("reservation:config:catalog:list")
    @GetMapping("/catalog/page")
    public R<PageResultVO<FeRsvCatalog>> catalogPage(@RequestParam(defaultValue = "1") Integer pageNum,
                                                    @RequestParam(defaultValue = "20") Integer pageSize,
                                                    @RequestParam(required = false) String keyword) {
        return R.ok(catalogService.page(pageNum, pageSize, keyword));
    }

    @SaCheckPermission("reservation:config:catalog:edit")
    @PostMapping("/catalog/save")
    public R<String> catalogSave(@RequestBody FeRsvCatalog entity) {
        return R.ok(String.valueOf(catalogService.save(entity)));
    }

    @SaCheckPermission("reservation:config:catalog:remove")
    @PostMapping("/catalog/remove")
    public R<Void> catalogRemove(@RequestBody FeRsvCatalog entity) {
        catalogService.delete(requireId(entity));
        return R.ok();
    }

    /**
     * 取实体主键，缺失直接给出可读报错。
     * 前端 remove 以 POST 体 {id} 提交，Jackson 只绑 id 一个字段，其余为 null。
     */
    private static Long requireId(Object entity) {
        if (entity == null) {
            throw new IllegalArgumentException("主键不能为空");
        }
        try {
            java.lang.reflect.Method getter = entity.getClass().getMethod("getId");
            Object value = getter.invoke(entity);
            if (value instanceof Long id) {
                return id;
            }
            if (value != null) {
                return Long.valueOf(value.toString());
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("无法读取主键：" + e.getMessage());
        }
        throw new IllegalArgumentException("主键不能为空");
    }
}
