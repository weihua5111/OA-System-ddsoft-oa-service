package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.api.vo.PortalConfigVO;
import org.flowengine.reservation.application.service.PortalApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.entity.FeRsvPortalI18n;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 门户配置接口。
 * 20261007-chenweihua：P0 §1.4 冻结的签名——路径挂 /reservation/portal/**，
 * 权限码 reservation:config:portal:*，分页参数 pageNum/pageSize 从 1 开始。
 */
@Slf4j
@RestController("reservationPortalController")
@RequestMapping("/reservation/portal")
@RequiredArgsConstructor
public class PortalController {

    private final PortalApplicationService portalService;

    /**
     * 取门户配置（免登录）。
     *
     * <p>{@code @SaIgnore} 是白标能力的硬性要求：外部人员（未登录）打开预约/报名/访客链接时，
     * 必须先能拿到 Logo、favicon、主题色才能渲染页面骨架。若这里要求登录，
     * 外部人员会看到一个没有样式的裸页面甚至直接被跳到登录页，白标就无从谈起。
     */
    @SaIgnore
    @GetMapping("/config")
    public R<PortalConfigVO> config(@RequestParam String portalKey) {
        return R.ok(portalService.getConfigByKey(portalKey));
    }

    /**
     * 取门户文案（免登录）。
     * 同上，页面文案要在渲染前就位。
     */
    @SaIgnore
    @GetMapping("/copy")
    public R<List<FeRsvPortalI18n>> copy(@RequestParam String portalId,
                                         @RequestParam(defaultValue = "zh-CN") String lang) {
        return R.ok(portalService.listCopy(parseId(portalId), lang));
    }

    /** 门户分页列表（管理端） */
    @SaCheckPermission("reservation:config:portal:list")
    @GetMapping("/page")
    public R<PageResultVO<FeRsvPortal>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                             @RequestParam(defaultValue = "20") Integer pageSize,
                                             @RequestParam(required = false) String bizForm,
                                             @RequestParam(required = false) String keyword) {
        return R.ok(portalService.page(pageNum, pageSize, bizForm, keyword));
    }

    /** 按业务形态列门户（管理端下拉选上级门户用） */
    @SaCheckPermission("reservation:config:portal:list")
    @GetMapping("/list")
    public R<List<FeRsvPortal>> list(@RequestParam(required = false) String bizForm) {
        return R.ok(portalService.listByBizForm(bizForm));
    }

    /** 新增门户 */
    @SaCheckPermission("reservation:config:portal:add")
    @PostMapping
    public R<String> add(@RequestBody FeRsvPortal portal) {
        // 返回字符串而非 Long：雪花 ID 是 19 位，JS Number 安全整数只有 16 位，
        // 返回数字会被前端 JSON 解析静默截断末位
        return R.ok(String.valueOf(portalService.insert(portal)));
    }

    /** 修改门户 */
    @SaCheckPermission("reservation:config:portal:edit")
    @PutMapping
    public R<Void> edit(@RequestBody FeRsvPortal portal) {
        portalService.update(portal);
        return R.ok();
    }

    /** 删除门户 */
    @SaCheckPermission("reservation:config:portal:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        portalService.deleteById(parseId(id));
        return R.ok();
    }

    /** 整批保存门户文案 */
    @SaCheckPermission("reservation:config:portal:edit")
    @PostMapping("/copy")
    public R<Integer> saveCopy(@RequestParam String portalId,
                               @RequestParam(defaultValue = "zh-CN") String lang,
                               @RequestBody List<FeRsvPortalI18n> items) {
        return R.ok(portalService.saveCopy(parseId(portalId), lang, items));
    }

    /**
     * 保存门户（§1.4 冻结 /reservation/portal/save，AdminCrud 通用入口）。
     * 按 id 判新增/更新。
     */
    @SaCheckPermission("reservation:config:portal:edit")
    @PostMapping("/save")
    public R<String> save(@RequestBody FeRsvPortal portal) {
        if (portal.getId() == null) {
            return R.ok(String.valueOf(portalService.insert(portal)));
        }
        portalService.update(portal);
        return R.ok(String.valueOf(portal.getId()));
    }

    /**
     * 整批保存门户文案（§1.4 冻结 /reservation/portal/copy/save，AdminCrud 通用入口）。
     * 前端 saveCopy 把 portalId/lang/items 打在一个 body 里 POST，这里拆出后委托 saveCopy。
     */
    @SaCheckPermission("reservation:config:portal:edit")
    @PostMapping("/copy/save")
    public R<Integer> saveCopyAlias(@RequestBody PortalCopySaveBody body) {
        String lang = body.lang == null ? "zh-CN" : body.lang;
        return R.ok(portalService.saveCopy(body.portalId, lang, body.items));
    }

    /** /copy/save 请求体：门户主键 + 语言 + 文案列表 */
    private static class PortalCopySaveBody {
        public Long portalId;
        public String lang;
        public List<FeRsvPortalI18n> items;
    }

    /**
     * 字符串转 Long，非法格式直接给出可读报错。
     * 不静默返回 null：那样上层会报「门户ID不能为空」，把「ID 格式错了」误导成「没传 ID」。
     */
    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("ID 格式错误：" + raw);
        }
    }
}
