package org.flowengine.appfa.compat.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.common.FaSql;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa首页配置/轮播/TabBar（自 srjeeping ConfigurationInfoController
 * / HomeCarouselController / CarouselApiController 1:1 迁移）。
 * 旧六张 fa_app_* 表在新库重建（db/20261027-appfa-compat.sql）；
 * carousel 详情读新库 sys_carousel / sys_carousel_image（与 fa-app 配置器已统一的那套数据同源），
 * 旧 /oa/admin/carousel 独立表数据不再双份维护——迁移口径：同一功能只认一张表。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa/admin")
public class FaConfigController {

    private final JdbcTemplate jdbcTemplate;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    /** 六张 fa_app_* 配置表映射（表名→响应键），与旧 FaAppSettingService 完全同构 */
    private static final Map<String, String> FA_TABLES = new LinkedHashMap<>() {{
        put("carouselList", "fa_app_carousel");
        put("notificationList", "fa_app_notification");
        put("informationList", "fa_app_information");
        put("appCategoryList", "fa_app_category");
        put("folderList", "fa_app_folder");
        put("contextMenuList", "fa_app_context_menu");
    }};

    /**
     * 获取 FaApp 完整页面配置：POST /fa/admin/config/getFaAppSetting
     * 存储权威= sys_personal_config 的 fa_app_setting KV（PC 配置器 fa-app-setting.vue →
     * admin-api FaAppAdminController 写的是 KV）；fa_app_* 六表仅存量兜底。
     * 口径：KV 有值即以 KV 为准（PC 保存生效优先），KV 缺失/异常才回落表数据。
     */
    @PostMapping("/config/getFaAppSetting")
    @SuppressWarnings("unchecked")
    public FaResult getFaAppSetting() {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : FA_TABLES.entrySet()) {
            List<Map<String, Object>> rows = jdbcTemplate.query(
                "select * from " + e.getValue() + " where del_flag = '0' order by sort asc",
                (rs, i) -> FaSql.rowToCamelMap(rs));
            result.put(e.getKey(), rows);
        }
        // KV 优先：PC 端新保存的配置（fa_app_setting）覆盖表兜底数据，保证「配什么显示什么」
        String kv = jdbcTemplate.query(
            "select config_value from sys_personal_config where config_key = 'fa_app_setting' limit 1",
            rs -> rs.next() ? rs.getString(1) : null);
        if (kv != null && !kv.isBlank()) {
            try {
                Map<String, Object> stored = objectMapper.readValue(kv, Map.class);
                for (String key : FA_TABLES.keySet()) {
                    Object fromKv = stored.get(key);
                    if (fromKv instanceof List<?> list) {
                        result.put(key, list);
                    }
                }
            } catch (Exception ex) {
                log.warn("[FaConfig] fa_app_setting KV 解析失败，用表数据: {}", ex.getMessage());
            }
        }
        return FaResult.ok(result);
    }

    /** TabBar 图标配置：POST /fa/admin/config/findAppIcon（body 为查询条件，可空）。
     * appfa 在 App.onLaunch（登录前）就调用拉底部导航，TabBar 是无用户数据的公开配置，
     * 与旧后台"启动即取"的可用性口径一致放匿名 */
    @SaIgnore
    @PostMapping("/config/findAppIcon")
    public FaResult findAppIcon(@RequestBody(required = false) Map<String, Object> body) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select * from configuration_info_appicon where del_flag = '0' order by sort asc",
            (rs, i) -> FaSql.rowToCamelMap(rs));
        // appfa custom-tab-bar 消费 name/title/url/type/icon/selectIcon/isCheck/isFixed；
        // 旧表列里 isCheck/isFixed 是 varchar('true'/'false')，rowToCamelMap 已原样透出
        return FaResult.ok(rows);
    }

    /**
     * 保存 TabBar 图标配置：POST /fa/admin/config/saveAppIcon，body=[AppIcon 数组]。
     * 1:1 旧 ConfigurationInfoController.saveAppIcon：逐条 upsert（id 空→UUID 插入，否则更新），
     * 更新列也只写 name/title/url/type/isCheck/icon/selectIcon（旧 AppIconDao.xml update 同款列集），
     * 不碰 sort/isFixed——PC 配置页与 appfa 读端同表同接口，保存即生效。
     */
    @PostMapping("/config/saveAppIcon")
    public FaResult saveAppIcon(@RequestBody List<Map<String, Object>> appIconList) {
        if (appIconList == null) {
            return FaResult.ok();
        }
        try {
            for (Map<String, Object> appIcon : appIconList) {
                String id = str(appIcon.get("id"));
                String name = str(appIcon.get("name"));
                String title = str(appIcon.get("title"));
                String url = str(appIcon.get("url"));
                String type = str(appIcon.get("type"));
                String isCheck = str(appIcon.get("isCheck"));
                String icon = str(appIcon.get("icon"));
                String selectIcon = str(appIcon.get("selectIcon"));
                if (id == null || id.isBlank()) {
                    jdbcTemplate.update(
                        "insert into configuration_info_appicon (id, name, title, url, type, is_check, icon, select_icon, create_date, del_flag, tenant_id) "
                        + "values (?,?,?,?,?,?,?,?,now(),'0','000000')",
                        cn.hutool.core.util.IdUtil.fastSimpleUUID(),
                        name, title, url, type, isCheck == null ? "true" : isCheck, icon, selectIcon);
                } else {
                    int n = jdbcTemplate.update(
                        "update configuration_info_appicon set name = ?, title = ?, url = ?, type = ?, is_check = ?, icon = ?, select_icon = ? where id = ?",
                        name, title, url, type, isCheck, icon, selectIcon, id);
                    if (n == 0) {
                        // 前端可能传了 temp id（新行未落库），按旧语义等价走插入（旧版 id 非空必命中，
                        // 新库 PC 页新建行 id 可能为空串或占位，此处兜底避免静默丢行）
                        jdbcTemplate.update(
                            "insert into configuration_info_appicon (id, name, title, url, type, is_check, icon, select_icon, create_date, del_flag, tenant_id) "
                            + "values (?,?,?,?,?,?,?,?,now(),'0','000000')",
                            cn.hutool.core.util.IdUtil.fastSimpleUUID(),
                            name, title, url, type, isCheck == null ? "true" : isCheck, icon, selectIcon);
                    }
                }
            }
            return FaResult.ok();
        } catch (Exception e) {
            log.error("[FaConfig] saveAppIcon 失败", e);
            return FaResult.fail("110000", e.getMessage());
        }
    }

    /** 删除 TabBar 图标：GET /fa/admin/config/deleteAppIcon?id=（旧实现物理删除，1:1 保持） */
    @GetMapping("/config/deleteAppIcon")
    public FaResult deleteAppIcon(@RequestParam(required = false) String id) {
        if (id == null || id.isBlank()) {
            return FaResult.fail("110000", "id不能为空");
        }
        try {
            int n = jdbcTemplate.update("delete from configuration_info_appicon where id = ?", id);
            // 用户口径：后端删 0 行不算成功
            return n > 0 ? FaResult.ok() : FaResult.fail("110000", "记录不存在");
        } catch (Exception e) {
            log.error("[FaConfig] deleteAppIcon 失败", e);
            return FaResult.fail("110000", e.getMessage());
        }
    }

    private static String str(Object v) {
        return v == null || "null".equals(String.valueOf(v)) ? null : String.valueOf(v);
    }

    /** 首页轮播全量：GET|POST /fa/admin/config/homeCarousel/getAll（旧接口不挑方法） */
    @RequestMapping(value = "/config/homeCarousel/getAll", method = {RequestMethod.GET, RequestMethod.POST})
    public FaResult homeCarouselGetAll(@RequestParam(required = false) Integer pageNo,
                                       @RequestParam(required = false) Integer pageSize) {
        int pn = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
        Long total = jdbcTemplate.queryForObject(
            "select count(*) from home_carousel where del_flag = '0'", Long.class);
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select * from home_carousel where del_flag = '0' order by sort asc limit ? offset ?",
            (rs, i) -> FaSql.rowToCamelMap(rs), ps, (long) (pn - 1) * ps);
        return FaResult.ok(rows).page(pn, ps, total == null ? 0 : total);
    }

    /** 轮播图详情（含图片列表）：GET /fa/admin/carousel/detail/{id} */
    @GetMapping("/carousel/detail/{id}")
    public FaResult carouselDetail(@PathVariable("id") String id) {
        if (id == null || !id.matches("\\d{1,19}")) {
            return FaResult.fail("110000", "轮播图ID非法");
        }
        Map<String, Object> carousel = jdbcTemplate.query(
            "select * from sys_carousel where id = ? and del_flag = '0'",
            rs -> rs.next() ? FaSql.rowToCamelMap(rs) : null, Long.valueOf(id));
        if (carousel == null) {
            return FaResult.fail("110000", "轮播图不存在");
        }
        List<Map<String, Object>> images = jdbcTemplate.query(
            "select * from sys_carousel_image where carousel_id = ? and del_flag = '0' order by sort_order asc",
            (rs, i) -> FaSql.rowToCamelMap(rs), Long.valueOf(id));
        // BannerSwiper 以 '1'/'2'/'3'/'4' 字符串严格比较 styleId（旧 CarouselVO 是字符串），
        // 新库 style_id 是 integer，这里显式转字符串对齐
        if (carousel.get("styleId") != null) {
            carousel.put("styleId", String.valueOf(carousel.get("styleId")));
        }
        // BannerSwiper 消费 images 优先（也有 imageList 兼容路径）、status===1 过滤由前端做
        carousel.put("images", images);
        carousel.put("imageList", images);
        return FaResult.ok(carousel);
    }

    /** 轮播列表（管理端选择器同源）：GET /fa/admin/carousel/list */
    @GetMapping("/carousel/list")
    public FaResult carouselList() {
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select * from sys_carousel where del_flag = '0' order by sort_order asc",
            (rs, i) -> FaSql.rowToCamelMap(rs));
        return FaResult.ok(rows);
    }
}
