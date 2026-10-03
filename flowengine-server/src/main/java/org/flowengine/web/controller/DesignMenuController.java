package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysDesignPage;
import org.flowengine.system.domain.SysDesignPageVersion;
import org.flowengine.system.domain.vo.SysDesignPageVo;
import org.flowengine.system.domain.vo.SysDesignPageVersionVo;
import org.flowengine.system.helper.DesignPageDeleteAuth;
import org.flowengine.system.mapper.SysDesignPageMapper;
import org.flowengine.system.mapper.SysDesignPageVersionMapper;
import org.springframework.web.bind.annotation.*;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260326-陈伟华-设计页面兼容控制器（适配 srjeeping 前端 API 路径）
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "DesignMenuController", name = "设计器菜单兼容API")
@RestController
@RequestMapping("/menu")
public class DesignMenuController {

    private final SysDesignPageMapper pageMapper;
    private final SysDesignPageVersionMapper versionMapper;

    /**
     * 保存单个设计页面
     * <p>
     * 补权限码：设计页面 payload 里会带事件动作配置，前端事件执行器用 new Function 求值这些表达式。
     * 归属校验只能防止改别人的页面，挡不住"任意登录用户都能往站点里塞可执行脚本"，
     * 因此这里再收一层功能权限，与「设计平台」菜单只对授权角色可见保持一致。
     */
    @Operation(summary = "保存单个设计页面", description = "兼容oa-jees…系统旧路径")
    @SaCheckPermission("system:designMenu:edit")
    @PostMapping("/saveDesignPage")
    @SaCheckLogin
    public R<Void> saveDesignPage(@RequestBody String pageData) {
        cn.hutool.json.JSONObject data;
        try {
            data = cn.hutool.json.JSONUtil.parseObj(pageData);
        } catch (Exception e) {
            log.error("解析页面数据失败：{}", e.getMessage());
            return R.fail("页面数据格式错误");
        }
        String pageId = data.getStr("id");
        if (StrUtil.isBlank(pageId)) {
            pageId = cn.hutool.core.util.IdUtil.fastSimpleUUID();
        }
        SysDesignPage existPage = pageMapper.selectById(pageId);
        SysDesignPage page = new SysDesignPage();
        page.setId(pageId);
        page.setName(data.getStr("name", "未命名页面"));
        page.setWidth(data.getInt("width", 1920));
        page.setHeight(data.getInt("height", 1080));
        page.setZoom(data.getBigDecimal("zoom", BigDecimal.ONE));
        page.setClip(data.getInt("clip", 0));
        page.setObjects(data.getStr("objects"));
        page.setBackgroundImage(data.getStr("backgroundImage"));
        page.setParentId(data.getStr("parentId"));
        page.setSort(data.getInt("sort", 0));
        page.setUserId(LoginHelper.getUserId());
        // 20260914-chenweihua-单页保存同样写入 extra_json，与全量保存字段一致
        cn.hutool.json.JSONObject extra = new cn.hutool.json.JSONObject();
        extra.set("pageEvents", data.getJSONArray("pageEvents"));
        String mode = data.getStr("previewDisplayMode");
        extra.set("previewDisplayMode", "autoScale".equals(mode) ? "autoScale" : "original");
        if (data.get("gridSettings") != null) {
            extra.set("gridSettings", data.get("gridSettings"));
        }
        page.setExtraJson(extra.toString());
        if (existPage == null) {
            pageMapper.insert(page);
            log.info("兼容接口新增页面成功，ID:{}", page.getId());
        } else {
            // 20261001-audit: 归属校验 —— 只允许本人覆盖自己的页面，防止越权覆盖他人页面并窃取归属。
            // 历史数据 userId 为空时放行（旧系统迁移数据无归属，允许接管），仅拒绝明确属于他人的页面。
            Long ownerId = existPage.getUserId();
            Long currentUserId = LoginHelper.getUserId();
            if (ownerId != null && !ownerId.equals(currentUserId)) {
                log.warn("越权覆盖他人页面被拒绝: pageId={}, owner={}, current={}", pageId, ownerId, currentUserId);
                return R.fail("页面不存在");
            }
            pageMapper.updateById(page);
            log.info("兼容接口更新页面成功，ID:{}", page.getId());
        }
        return R.ok();
    }

    @Operation(summary = "获取单个设计页面", description = "兼容oa-jees…系统旧路径；仅返回当前登录用户自己的页面")
    @GetMapping("/getDesignPage")
    @SaCheckLogin
    public R<SysDesignPageVo> getDesignPage(@Parameter(description = "页面ID") @RequestParam String id) {
        if (StrUtil.isBlank(id)) {
            return R.fail("页面ID不能为空");
        }
        // 20260913-chenweihua-切页懒加载会频繁调用；校验归属，禁止读到他人页面
        var loginUser = LoginHelper.getLoginUser();
        if (loginUser == null || loginUser.getUserId() == null) {
            return R.fail("未登录或会话已过期");
        }
        Long userId = loginUser.getUserId();
        SysDesignPage page = pageMapper.selectById(id);
        if (page == null) {
            return R.fail("页面不存在");
        }
        if (!userId.equals(page.getUserId())) {
            return R.fail("页面不存在");
        }
        if (page.getDelFlag() != null && !"0".equals(page.getDelFlag())) {
            return R.fail("页面不存在");
        }
        // 20260913-chenweihua-无 MapStruct Converter；与 SysDesignPageServiceImpl 一致用 BeanUtil，避免切页懒加载失败
        return R.ok(BeanUtil.copyProperties(page, SysDesignPageVo.class));
    }

    /**
     * 归属校验：页面必须存在、未软删，且仅创建人可操作（历史数据无创建人时放行）。
     * 校验失败返回 null，由调用方统一返回「页面不存在」，避免泄露他人页面版本信息。
     */
    private SysDesignPage assertPageOwned(String pageId) {
        if (StrUtil.isBlank(pageId)) {
            return null;
        }
        SysDesignPage page = pageMapper.selectById(pageId);
        if (page == null || (page.getDelFlag() != null && !"0".equals(page.getDelFlag()))) {
            return null;
        }
        var loginUser = LoginHelper.getLoginUser();
        if (loginUser == null || loginUser.getUserId() == null) {
            return null;
        }
        if (!DesignPageDeleteAuth.canDelete(page, loginUser.getUserId())) {
            return null;
        }
        return page;
    }

    @Operation(summary = "保存页面版本快照", description = "兼容oa-jees…系统旧路径")
    @SaCheckPermission("system:designMenu:edit")
    @PostMapping("/savePageVersion")
    @SaCheckLogin
    public R<Void> savePageVersion(@RequestBody cn.hutool.json.JSONObject data) {
        if (data == null) {
            return R.fail("版本数据不能为空");
        }
        String pageId = data.getStr("pageId");
        // 20261001-audit: 归属校验 —— 版本挂载在本人页面上，防止越权向他人页面写入版本
        if (assertPageOwned(pageId) == null) {
            return R.fail("页面不存在");
        }
        SysDesignPageVersion version = new SysDesignPageVersion();
        version.setId(IdUtil.fastSimpleUUID());
        version.setPageId(pageId);
        version.setLabel(data.getStr("label", ""));
        // 2026-09-15 chenweihua：写入 version 列（与表结构对齐；无则用 label / 时间戳）
        String ver = data.getStr("version");
        if (StrUtil.isBlank(ver)) {
            ver = StrUtil.blankToDefault(data.getStr("label"), String.valueOf(System.currentTimeMillis()));
        }
        version.setVersion(ver);
        version.setPayload(data.getStr("payload"));
        version.setSource(data.getStr("source", "manual"));
        version.setCreatedAt(data.getLong("createdAt", System.currentTimeMillis()));
        versionMapper.insert(version);
        log.info("兼容接口保存页面版本成功，pageId:{}，versionId:{}", version.getPageId(), version.getId());
        return R.ok();
    }

    @Operation(summary = "获取页面版本列表", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/getPageVersionList")
    @SaCheckLogin
    public R<List<SysDesignPageVersionVo>> getPageVersionList(
            @Parameter(description = "页面ID") @RequestParam String pageId) {
        if (StrUtil.isBlank(pageId)) {
            return R.fail("页面ID不能为空");
        }
        // 20261001-audit: 归属校验 —— 版本列表仅本人页面可见，防止越权读取他人页面版本
        if (assertPageOwned(pageId) == null) {
            return R.fail("页面不存在");
        }
        LambdaQueryWrapper<SysDesignPageVersion> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(SysDesignPageVersion::getPageId, pageId)
                .orderByDesc(SysDesignPageVersion::getCreatedAt);
        List<SysDesignPageVersion> versions = versionMapper.selectList(wrapper);
        // 20260913-chenweihua-同上，无 MapStruct 映射时用 BeanUtil
        return R.ok(BeanUtil.copyToList(versions, SysDesignPageVersionVo.class));
    }

    @Operation(summary = "删除页面版本", description = "兼容oa-jees…系统旧路径")
    @SaCheckPermission("system:designMenu:remove")
    @PostMapping("/deletePageVersion")
    @SaCheckLogin
    public R<Void> deletePageVersion(@RequestBody cn.hutool.json.JSONObject data) {
        String versionId = data.getStr("remoteId");
        if (StrUtil.isBlank(versionId)) {
            return R.fail("版本ID不能为空");
        }
        // 20261001-audit: 归属校验 —— 版本归属经 pageId 联查，仅本人页面版本可删，防止越权删除他人版本
        SysDesignPageVersion targetVersion = versionMapper.selectById(versionId);
        if (targetVersion == null) {
            return R.fail("版本不存在");
        }
        if (assertPageOwned(targetVersion.getPageId()) == null) {
            return R.fail("页面不存在");
        }
        versionMapper.deleteById(versionId);
        log.info("兼容接口删除页面版本成功，versionId:{}", versionId);
        return R.ok();
    }

    @Operation(summary = "删除设计页面", description = "兼容oa-jees…系统旧路径；仅创建人可删，软删除")
    @SaCheckPermission("system:designMenu:remove")
    @PostMapping("/deleteDesignPage")
    @SaCheckLogin
    public R<Void> deleteDesignPage(@RequestBody cn.hutool.json.JSONObject data) {
        String id = data.getStr("id");
        if (StrUtil.isBlank(id)) {
            return R.fail("页面ID不能为空");
        }
        // 2026-09-16 chenweihua：后端强制仅创建人可删；与 DesignPageDeleteAuth / 前端 designPageAuth 一致；以后可按角色扩展
        var loginUser = LoginHelper.getLoginUser();
        if (loginUser == null || loginUser.getUserId() == null) {
            return R.fail("未登录或会话已过期");
        }
        Long userId = loginUser.getUserId();
        SysDesignPage page = pageMapper.selectById(id);
        if (page == null || (page.getDelFlag() != null && !"0".equals(page.getDelFlag()))) {
            return R.fail("页面不存在");
        }
        if (!DesignPageDeleteAuth.canDelete(page, userId)) {
            return R.fail("仅创建人可删除该页面");
        }
        Date now = new Date();
        LambdaUpdateWrapper<SysDesignPage> up = new LambdaUpdateWrapper<>();
        up.eq(SysDesignPage::getId, id)
                .eq(SysDesignPage::getDelFlag, "0")
                .set(SysDesignPage::getDelFlag, "2")
                .set(SysDesignPage::getUpdateBy, userId)
                .set(SysDesignPage::getUpdateTime, now);
        pageMapper.update(null, up);
        log.info("兼容接口软删除设计页面成功，id:{}，operator:{}", id, userId);
        return R.ok();
    }

    @Operation(summary = "获取菜单类型列表", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/findMenuType")
    @SaCheckLogin
    public R<List<Map<String, Object>>> findMenuType() {
        List<Map<String, Object>> types = new ArrayList<>();
        Map<String, Object> defaultType = new LinkedHashMap<>();
        defaultType.put("id", "biz-container");
        defaultType.put("name", "业务容器");
        defaultType.put("choose", "1");
        types.add(defaultType);
        return R.ok(types);
    }

    @Operation(summary = "获取指定类型的菜单树", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/getMenuByMenuType")
    @SaCheckLogin
    public R<Map<String, Object>> getMenuByMenuType(
            @RequestParam(required = false, defaultValue = "biz-container") String type,
            @RequestParam(required = false, defaultValue = "0") String parentId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("menuType", type);
        result.put("menuList", new ArrayList<>());
        result.put("bizContainerMenus", new ArrayList<>());
        return R.ok(result);
    }
}
