package org.flowengine.appfa.compat.controller;

import cn.hutool.core.util.IdUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa通讯录/人员选择器（自 srjeeping UserSelectorController /
 * OfficeApiController / OfficeLazyLoadController / UserApiController 1:1 迁移）。
 * 组织维度旧 sys_office → 新 sys_dept（oa-service 已统一）；收藏/常用联系人表
 * oa_favuser / oa_recentuser 本次重建（db/20261027-appfa-compat.sql）。
 * 字段口径按 appfa 实际消费：contact.vue / DeptTreeNode / select.vue / contact/detail。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaUserController {

    private final JdbcTemplate jdbcTemplate;

    /** 部门树（一次性全量）：GET /fa/admin/userselector/tree */
    @GetMapping("/admin/userselector/tree")
    public FaResult tree() {
        List<Map<String, Object>> depts = jdbcTemplate.query(
            "select dept_id, parent_id, dept_name, order_num from sys_dept "
            + "where del_flag = '0' and status = '0' order by parent_id, order_num",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", String.valueOf(rs.getLong("dept_id")));
                m.put("parentId", String.valueOf(rs.getLong("parent_id")));
                m.put("name", rs.getString("dept_name"));
                m.put("title", rs.getString("dept_name"));
                m.put("children", new ArrayList<>());
                return m;
            });
        return FaResult.ok(buildTree(depts));
    }

    /**
     * 人员列表：GET /fa/admin/userselector/list?id=&name=&pageNo=&pageSize=
     * id 前缀语义对齐旧实现：$often=常用联系人、$favorite=收藏、其余按部门ID过滤；
     * 不带 id 时全量按姓名搜索（contact.vue 搜索路径）。
     * <p>
     * 20261028-安全整改（BUG-010，审计 P1）：非本人手机/邮箱/地址脱敏。
     * 原实现仅登录即可枚举全员完整联系方式（PII 批量泄露），现对非本人行脱敏，
     * 保留姓名/部门/头像/职位等通讯录核心信息，堵批量 PII 收集。
     */
    @GetMapping("/admin/userselector/list")
    public FaResult list(@RequestParam(required = false) String id,
                         @RequestParam(required = false) String name,
                         @RequestParam(required = false) Integer pageNo,
                         @RequestParam(required = false) Integer pageSize,
                         @RequestParam(required = false) String keyword,
                         @RequestParam(required = false) String officeId,
                         HttpServletRequest request) {
        // 参数兼容：contact.vue 用 id 传部门、select.vue 用 officeId 传部门，两者等价
        if ((id == null || id.isBlank()) && officeId != null && !officeId.isBlank()) {
            id = officeId;
        }
        String uid = FaAuth.currentUserId(request);
        int pn = FaAuth.pageNo(pageNo);
        int ps = FaAuth.pageSize(pageSize, 100);

        StringBuilder sql = new StringBuilder(
            "select cast(u.user_id as varchar) as id, u.nick_name as name, u.user_name as loginame, "
            + "u.phonenumber as mobile, u.email, coalesce(p.photo, o.url) as photo, "
            + "d.dept_name as dept, u.post_name as position, u.address, u.employee_no as jobno, "
            + "(case when f.favuserid is not null then '1' else '0' end) as isfav, u.sex "
            + "from sys_user u left join sys_dept d on d.dept_id = u.dept_id "
            + "left join fa_user_profile p on p.user_id = u.user_id::varchar "
            // avatar 列存的是 oss_id（bigint），直接透给前端会成坏图；经 sys_oss 解析成可访问 URL
            + "left join sys_oss o on o.oss_id = u.avatar "
            + "left join oa_favuser f on f.favuserid = u.user_id::varchar and f.userid = ? ");
        List<Object> args = new ArrayList<>();
        args.add(uid == null ? "-1" : uid);
        sql.append(" where u.del_flag = '0' and u.status = '0'");

        String kw = name != null && !name.isBlank() ? name : keyword;
        if (id != null && id.startsWith("$often") && uid != null) {
            sql.append(" and u.user_id::varchar in (select refuserid from oa_recentuser where userid = ?)");
            args.add(uid);
        } else if (id != null && id.startsWith("$favorite") && uid != null) {
            sql.append(" and exists (select 1 from oa_favuser f2 where f2.userid = ? and f2.favuserid = u.user_id::varchar)");
            args.add(uid);
        } else if (id != null && id.matches("\\d{1,19}")) {
            // 部门ID过滤：本部门 + 全部子孙部门（对齐旧 parent_ids 口径，新库用 ancestors 逗号链）
            // dept_id 是 bigint，参数强制 ::bigint，避免 PG「bigint = varchar」类型错
            sql.append(" and (u.dept_id = ?::bigint or u.dept_id in "
                + "(select dd.dept_id from sys_dept dd where dd.ancestors like ? or dd.ancestors like ? or dd.ancestors like ?))");
            args.add(id);
            args.add(id + ",%");
            args.add("%," + id + ",%");
            args.add("%," + id);
        } else if (id != null && !id.isBlank() && !id.startsWith("$")) {
            // 非数字部门ID（旧 varchar 主键遗留形态）不参与过滤，退化为全量，防注入
            log.debug("[FaUser] 非法部门ID忽略: {}", id);
        }
        if (kw != null && !kw.isBlank()) {
            sql.append(" and (u.nick_name ilike ? or u.user_name ilike ? or u.phonenumber like ?)");
            args.add("%" + kw + "%");
            args.add("%" + kw + "%");
            args.add("%" + kw + "%");
        }
        sql.append(" order by u.create_time asc limit ? offset ?");
        args.add(ps);
        args.add((long) (pn - 1) * ps);

        List<Map<String, Object>> rows = jdbcTemplate.query(sql.toString(),
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", rs.getString("id"));
                m.put("name", rs.getString("name"));
                m.put("loginame", rs.getString("loginame"));
                // 20261028-安全整改（BUG-010）：非本人联系方式脱敏
                boolean self = uid != null && uid.equals(rs.getString("id"));
                m.put("mobile", self ? rs.getString("mobile") : maskMobile(rs.getString("mobile")));
                m.put("email", self ? rs.getString("email") : maskEmail(rs.getString("email")));
                m.put("photo", rs.getString("photo"));
                m.put("dept", rs.getString("dept"));
                m.put("deptName", rs.getString("dept"));
                m.put("position", rs.getString("position"));
                m.put("address", self ? rs.getString("address") : maskAddress(rs.getString("address")));
                m.put("jobno", rs.getString("jobno"));
                m.put("isfav", rs.getString("isfav"));
                m.put("sex", rs.getString("sex"));
                m.put("onTheJob", "1");
                return m;
            }, args.toArray());
        return FaResult.ok(rows).page(pn, ps, rows.size() < ps ? (long) (pn - 1) * ps + rows.size() : (long) pn * ps + 1);
    }

    /** 设置收藏：POST /fa/admin/userselector/setfavuser {adduserids:[],deluserids:[]} */
    @PostMapping("/admin/userselector/setfavuser")
    public FaResult setFavUser(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        List<Object> add = asList(body.get("adduserids"));
        List<Object> del = asList(body.get("deluserids"));
        for (Object fav : add) {
            int exists = jdbcTemplate.queryForObject(
                "select count(*) from oa_favuser where userid = ? and favuserid = ?",
                Integer.class, uid, String.valueOf(fav));
            if (exists == 0) {
                jdbcTemplate.update("insert into oa_favuser (id, userid, favuserid) values (?,?,?)",
                    IdUtil.fastSimpleUUID(), uid, String.valueOf(fav));
            }
        }
        for (Object fav : del) {
            jdbcTemplate.update("delete from oa_favuser where userid = ? and favuserid = ?",
                uid, String.valueOf(fav));
        }
        return FaResult.ok().message("保存成功");
    }

    /** 设置常用联系人：POST /fa/admin/userselector/setoftenuser {userids:[]} */
    @PostMapping("/admin/userselector/setoftenuser")
    public FaResult setOftenUser(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        // 旧实现是 usecount 累加；appfa 只在选人确认后调用，按 replace 语义清旧插新更贴近预期
        jdbcTemplate.update("delete from oa_recentuser where userid = ?", uid);
        for (Object u : asList(body.get("userids"))) {
            jdbcTemplate.update(
                "insert into oa_recentuser (id, userid, refuserid, usecount, usetime) values (?,?,?,1,now())",
                IdUtil.fastSimpleUUID(), uid, String.valueOf(u));
        }
        return FaResult.ok().message("保存成功");
    }

    /** 部门列表：GET /fa/admin/api/office/findList（旧口径全量扁平数组） */
    @GetMapping("/admin/api/office/findList")
    public FaResult officeFindList(@RequestParam(required = false) String id,
                                   @RequestParam(required = false) String type) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select dept_id, parent_id, dept_name, order_num, dept_category from sys_dept "
            + "where del_flag = '0' and status = '0' order by parent_id, order_num",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", String.valueOf(rs.getLong("dept_id")));
                m.put("parentId", String.valueOf(rs.getLong("parent_id")));
                m.put("name", rs.getString("dept_name"));
                m.put("sort", rs.getObject("order_num"));
                m.put("type", rs.getString("dept_category"));
                return m;
            });
        return FaResult.ok(rows);
    }

    /**
     * 部门懒加载：GET /fa/api/office/lazyLoadChildren?parentId=
     * contact.vue 消费 data.children（子部门）+ data.users（本级人员）
     */
    @GetMapping("/api/office/lazyLoadChildren")
    public FaResult lazyLoadChildren(@RequestParam(required = false) String parentId) {
        if (parentId != null && !parentId.isBlank() && !parentId.matches("\\d{1,19}")) {
            return FaResult.fail("110000", "部门ID非法");
        }
        String pid = parentId == null || parentId.isBlank() ? "0" : parentId;
        List<Map<String, Object>> children = jdbcTemplate.query(
            "select dept_id, parent_id, dept_name, order_num, "
            + "exists(select 1 from sys_dept c where c.parent_id = sys_dept.dept_id and c.del_flag = '0') as has_children, "
            + "(select count(*) from sys_user u where u.dept_id = sys_dept.dept_id and u.del_flag = '0' and u.status = '0') as user_count "
            + "from sys_dept where del_flag = '0' and status = '0' and parent_id = ?::bigint order by order_num",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", String.valueOf(rs.getLong("dept_id")));
                m.put("parentId", String.valueOf(rs.getLong("parent_id")));
                m.put("name", rs.getString("dept_name"));
                m.put("title", rs.getString("dept_name"));
                m.put("hasChildren", rs.getBoolean("has_children"));
                m.put("isLeaf", rs.getBoolean("has_children") ? "0" : "1");
                m.put("userCount", rs.getObject("user_count"));
                return m;
            }, pid);

        List<Map<String, Object>> users = new ArrayList<>();
        if (!pid.equals("0")) {
            users = jdbcTemplate.query(
                "select cast(u.user_id as varchar) as id, u.nick_name as name, "
                + "coalesce(p.photo, o.url) as photo, u.post_name as position "
                + "from sys_user u left join fa_user_profile p on p.user_id = u.user_id::varchar "
                // avatar 存 oss_id（bigint），必须经 sys_oss 换 URL，直出数字串前端是坏图
                + "left join sys_oss o on o.oss_id = u.avatar "
                + "where u.dept_id = ?::bigint and u.del_flag = '0' and u.status = '0' order by u.create_time",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getString("id"));
                    m.put("name", rs.getString("name"));
                    m.put("photo", rs.getString("photo"));
                    m.put("position", rs.getString("position"));
                    m.put("type", "user");
                    return m;
                }, pid);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("children", children);
        data.put("users", users);
        return FaResult.ok(data);
    }

    /**
     * 用户详情：GET /fa/admin/api/user/getUser?id=
     * <p>
     * 20261028-安全整改（BUG-010，审计 P1）：非本人手机/邮箱/地址脱敏，堵 PII 枚举。
     */
    @GetMapping("/admin/api/user/getUser")
    public FaResult getUser(@RequestParam String id, HttpServletRequest request) {
        if (!id.matches("\\d{1,19}")) {
            return FaResult.fail("110000", "用户ID非法");
        }
        String uid = FaAuth.currentUserId(request);
        Map<String, Object> vo = jdbcTemplate.query(
            "select cast(u.user_id as varchar) as id, u.user_name as login_name, u.nick_name as name, "
            + "u.phonenumber as mobile, u.email, u.address, u.sex, u.employee_no as no, "
            + "coalesce(p.photo, o.url) as photo, p.wxqrcode, "
            + "d.dept_name, u.post_name "
            + "from sys_user u "
            + "left join sys_dept d on d.dept_id = u.dept_id "
            + "left join fa_user_profile p on p.user_id = u.user_id::varchar "
            // avatar 存 oss_id（bigint），经 sys_oss 换可访问 URL
            + "left join sys_oss o on o.oss_id = u.avatar "
            + "where u.user_id = ?::bigint and u.del_flag = '0'",
            rs -> rs.next() ? org.flowengine.appfa.compat.common.FaSql.rowToCamelMap(rs) : null, id);
        if (vo == null) {
            return FaResult.fail("110000", "用户不存在");
        }
        // 20261028-安全整改（BUG-010）：非本人联系方式脱敏
        if (uid == null || !uid.equals(vo.get("id"))) {
            vo.put("mobile", maskMobile((String) vo.get("mobile")));
            vo.put("email", maskEmail((String) vo.get("email")));
            vo.put("address", maskAddress((String) vo.get("address")));
        }
        Map<String, Object> office = new LinkedHashMap<>();
        office.put("name", vo.get("deptName"));
        vo.put("office", office);
        vo.put("officeName", vo.get("deptName"));
        vo.put("companyName", vo.get("deptName"));
        vo.put("profession", vo.get("postName"));
        vo.put("post", vo.get("postName"));
        vo.put("wxqrCode", vo.get("wxqrcode"));
        vo.put("wechatId", vo.get("wxqrcode"));
        vo.put("currentAddress", vo.get("address"));
        return FaResult.ok(vo);
    }

    // ==================== 私有工具 ====================

    /** 20261028-安全整改（BUG-010）：手机号脱敏（138****0001）；非 11 位手机形态按前3后2保留 */
    private static String maskMobile(String v) {
        if (v == null || v.isBlank()) {
            return v;
        }
        v = v.trim();
        if (v.length() == 11 && v.matches("1\\d{10}")) {
            return v.substring(0, 3) + "****" + v.substring(7);
        }
        if (v.length() >= 7) {
            return v.substring(0, 3) + "****" + v.substring(v.length() - 2);
        }
        return "****";
    }

    /** 20261028-安全整改（BUG-010）：邮箱脱敏（a***@domain） */
    private static String maskEmail(String v) {
        if (v == null || v.isBlank()) {
            return v;
        }
        int at = v.indexOf('@');
        if (at > 0) {
            String name = v.substring(0, at);
            String domain = v.substring(at);
            return (name.length() > 1 ? name.substring(0, 1) + "***" : "***") + domain;
        }
        return v.length() >= 3 ? v.substring(0, 1) + "***" : "***";
    }

    /** 20261028-安全整改（BUG-010）：地址脱敏（前4字+***） */
    private static String maskAddress(String v) {
        if (v == null || v.isBlank()) {
            return v;
        }
        return v.length() <= 4 ? "***" : v.substring(0, 4) + "***";
    }

    private static List<Object> asList(Object v) {
        if (v instanceof List<?> l) {
            return new ArrayList<>(l);
        }
        return List.of();
    }

    /** 扁平部门列表构树 */
    private static List<Map<String, Object>> buildTree(List<Map<String, Object>> depts) {
        Map<String, Map<String, Object>> byId = new LinkedHashMap<>();
        depts.forEach(d -> byId.put(String.valueOf(d.get("id")), d));
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> d : depts) {
            Map<String, Object> parent = byId.get(String.valueOf(d.get("parentId")));
            if (parent != null && !String.valueOf(parent.get("id")).equals(String.valueOf(d.get("id")))) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> kids = (List<Map<String, Object>>) parent.get("children");
                kids.add(d);
            } else {
                roots.add(d);
            }
        }
        return roots;
    }
}
