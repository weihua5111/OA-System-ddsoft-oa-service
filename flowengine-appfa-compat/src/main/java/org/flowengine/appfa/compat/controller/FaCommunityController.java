package org.flowengine.appfa.compat.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.common.FaSql;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa知识社区文章（自 srjeeping CommunitiesController 1:1 迁移）。
 * 数据源 article_info / article_content / article_like_rel / article_collection /
 * article_popularity_rel（四张子表为本次 db/20261027-appfa-compat.sql 新建，
 * article_info 复用新库既有表并增补旧列）。
 * 路径说明：appfa 的 /communities/* 走 vite 通用 /api 代理 → 本模块 /fa/communities/*。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa/communities")
public class FaCommunityController {

    private final JdbcTemplate jdbcTemplate;

    /** 文章列表：GET /fa/communities/getArticleList */
    @GetMapping("/getArticleList")
    public FaResult getArticleList(@RequestParam(required = false) String columnId,
                                   @RequestParam(required = false) String classId,
                                   @RequestParam(required = false) String moduleId,
                                   @RequestParam(required = false) String articleType,
                                   @RequestParam(required = false) String title,
                                   @RequestParam(required = false) String keyWork,
                                   @RequestParam(required = false) String keyWord,
                                   @RequestParam(required = false) String withoutContent,
                                   @RequestParam(required = false) Integer pageNo,
                                   @RequestParam(required = false) Integer pageSize,
                                   HttpServletRequest request) {
        int pn = FaAuth.pageNo(pageNo);
        int ps = FaAuth.pageSize(pageSize, 10);
        // 可见性口径对齐新 community 模块：文章写侧用 audit_status（0待审1通过2拒绝，InfoArticleServiceImpl），
        // 旧 srjeeping 的 status='2' 在新库无写入方；audit_status 为空的存量/直插数据按可见处理
        StringBuilder where = new StringBuilder(" where a.del_flag = '0' and (a.audit_status is null or a.audit_status = '1')");
        List<Object> args = new ArrayList<>();
        if (columnId != null && !columnId.isBlank()) {
            where.append(" and a.column_id = ?");
            args.add(columnId);
        }
        if (classId != null && !classId.isBlank()) {
            where.append(" and a.class_id = ?");
            args.add(classId);
        }
        if (moduleId != null && !moduleId.isBlank()) {
            where.append(" and a.module_id = ?");
            args.add(moduleId);
        }
        if (articleType != null && !articleType.isBlank()) {
            where.append(" and a.article_type = ?");
            args.add(articleType);
        }
        String kw = keyWork != null ? keyWork : keyWord;
        if (title != null && !title.isBlank()) {
            where.append(" and a.article_title ilike ?");
            args.add("%" + title + "%");
        }
        if (kw != null && !kw.isBlank()) {
            where.append(" and (a.article_title ilike ? or a.article_content ilike ?)");
            args.add("%" + kw + "%");
            args.add("%" + kw + "%");
        }

        Long total = jdbcTemplate.queryForObject(
            "select count(*) from article_info a" + where, Long.class, args.toArray());

        boolean skipContent = "1".equals(withoutContent);
        String contentExpr = skipContent ? "''" : "coalesce(c.article_content, '')";
        String sql = "select a.id, a.article_title, a.article_type, a.column_id, a.class_id, "
            + "cast(a.user_id as varchar) as user_id, a.user_name, a.user_photo, "
            + "a.read_count, a.like_count, a.comment_count, a.is_top, a.is_fine, "
            + "coalesce(to_char(a.create_date,'yyyy-mm-dd hh24:mi:ss'), to_char(a.create_time,'yyyy-mm-dd hh24:mi:ss')) as create_date, "
            + "a.home_page_imag, " + contentExpr + " as body_content "
            + "from article_info a left join article_content c on c.id = a.content_id and c.del_flag = '0'"
            + where + " order by a.is_top desc, a.create_date desc nulls last, a.id desc limit ? offset ?";
        List<Object> qargs = new ArrayList<>(args);
        qargs.add(ps);
        qargs.add((long) (pn - 1) * ps);
        String currentUserId = FaAuth.currentUserId(request);

        List<Map<String, Object>> list = jdbcTemplate.query(sql, (rs, i) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            String infoId = String.valueOf(rs.getLong("id"));
            item.put("infoId", infoId);
            item.put("id", infoId);
            item.put("articleTitle", rs.getString("article_title"));
            item.put("title", rs.getString("article_title"));
            item.put("articleType", rs.getString("article_type"));
            item.put("columnId", rs.getString("column_id"));
            item.put("classId", rs.getString("class_id"));
            item.put("sendId", rs.getString("user_id"));
            item.put("sendUserName", rs.getString("user_name"));
            item.put("sendUserPath", rs.getString("user_photo"));
            item.put("popularity", rs.getObject("read_count"));
            item.put("readCount", rs.getObject("read_count"));
            item.put("likeNum", rs.getObject("like_count"));
            item.put("replies", rs.getObject("comment_count"));
            item.put("isTop", rs.getString("is_top"));
            item.put("isFine", rs.getString("is_fine"));
            item.put("createDate", rs.getString("create_date"));
            item.put("coverImage", rs.getString("home_page_imag"));
            String body = rs.getString("body_content");
            item.put("articleContent", body);
            // contentSummary：旧实现取正文纯文本前100字
            item.put("contentSummary", body == null ? "" : plainSummary(body));
            // 点赞/收藏态：列表页逐条子查询在移动端可接受（分页后 ≤ pageSize 条）
            if (currentUserId != null) {
                Integer zan = jdbcTemplate.queryForObject(
                    "select count(*) from article_like_rel where article_info_id = ? and user_id = ? and del_flag = '0'",
                    Integer.class, infoId, currentUserId);
                Integer col = jdbcTemplate.queryForObject(
                    "select count(*) from article_collection where article_info_id = ? and user_id = ? and del_flag = '0'",
                    Integer.class, infoId, currentUserId);
                item.put("isZan", zan != null && zan > 0 ? "1" : "0");
                item.put("isCollection", col != null && col > 0 ? "1" : "0");
            } else {
                item.put("isZan", "0");
                item.put("isCollection", "0");
            }
            return item;
        }, qargs.toArray());

        return FaResult.ok(list).page(pn, ps, total == null ? 0 : total);
    }

    /** 文章详情：GET /fa/communities/getArticle?infoId=（同时记一次人气，对齐旧行为） */
    @GetMapping("/getArticle")
    public FaResult getArticle(@RequestParam String infoId, HttpServletRequest request) {
        if (!infoId.matches("\\d{1,19}")) {
            return FaResult.fail("110000", "文章ID非法");
        }
        Map<String, Object> detail = jdbcTemplate.query(
            "select a.*, coalesce(c.article_content, a.article_content) as full_content "
            + "from article_info a left join article_content c on c.id = a.content_id and c.del_flag = '0' "
            + "where a.id = ? and a.del_flag = '0'",
            rs -> rs.next() ? camelOne(rs) : null, Long.valueOf(infoId));
        if (detail == null) {
            return FaResult.fail("110000", "文章不存在");
        }
        String uid = FaAuth.currentUserId(request);
        if (uid != null) {
            // 人气+1 与访问记录（旧 getArticle 副作用）
            jdbcTemplate.update("update article_info set read_count = coalesce(read_count,0) + 1 where id = ?",
                Long.valueOf(infoId));
            jdbcTemplate.update("insert into article_popularity_rel (id, article_info_id, user_id, create_date, del_flag, tenant_id) values (?,?,?,now(),'0','000000')",
                cn.hutool.core.util.IdUtil.fastSimpleUUID(), infoId, uid);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("infoId", String.valueOf(detail.get("id")));
        out.put("id", String.valueOf(detail.get("id")));
        out.put("articleTitle", detail.get("articleTitle"));
        out.put("articleContent", detail.get("fullContent"));
        out.put("content", detail.get("fullContent"));
        out.put("sendUserName", detail.get("userName"));
        out.put("sendUserPhoto", detail.get("userPhoto"));
        out.put("columnName", detail.get("articleType"));
        out.put("articleTypeName", detail.get("articleType"));
        out.put("coverImage", detail.get("homePageImag"));
        out.put("createDate", detail.get("createDate") != null ? detail.get("createDate") : detail.get("createTime"));
        out.put("likeNum", detail.get("likeCount"));
        out.put("popularity", detail.get("readCount"));
        out.put("isTop", detail.get("isTop"));
        out.put("isFine", detail.get("isFine"));
        out.put("columnId", detail.get("columnId"));
        out.put("classId", detail.get("classId"));
        if (uid != null) {
            Integer zan = jdbcTemplate.queryForObject(
                "select count(*) from article_like_rel where article_info_id = ? and user_id = ? and del_flag = '0'",
                Integer.class, infoId, uid);
            Integer col = jdbcTemplate.queryForObject(
                "select count(*) from article_collection where article_info_id = ? and user_id = ? and del_flag = '0'",
                Integer.class, infoId, uid);
            out.put("isZan", zan != null && zan > 0 ? "1" : "0");
            out.put("isCollection", col != null && col > 0 ? "1" : "0");
        }
        return FaResult.ok(out);
    }

    /** 文章类型列表：GET /fa/communities/getArticleTypeList（旧口径来自数据字典） */
    @GetMapping("/getArticleTypeList")
    public FaResult getArticleTypeList() {
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select dict_value as value, dict_label as label from sys_dict_data "
            + "where dict_type in ('article_type','知识社区文章类型') order by dict_sort",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("value", rs.getString("value"));
                m.put("label", rs.getString("label"));
                m.put("name", rs.getString("label"));
                return m;
            });
        return FaResult.ok(rows);
    }

    /** 本周热议：GET /fa/communities/getWeekHeatArticle */
    @GetMapping("/getWeekHeatArticle")
    public FaResult getWeekHeatArticle(@RequestParam(required = false) Integer pageSize) {
        int ps = FaAuth.pageSize(pageSize, 5);
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select cast(id as varchar) as info_id, article_title, coalesce(to_char(create_date,'yyyy-mm-dd hh24:mi:ss'),"
            + " to_char(create_time,'yyyy-mm-dd hh24:mi:ss')) as create_date, user_name, home_page_imag, read_count "
            + "from article_info where del_flag = '0' and (audit_status is null or audit_status = '1') "
            + "and coalesce(create_date, create_time) >= now() - interval '7 days' "
            + "order by coalesce(read_count,0) desc limit ?",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("infoId", rs.getString("info_id"));
                m.put("articleTitle", rs.getString("article_title"));
                m.put("createDate", rs.getString("create_date"));
                m.put("sendUserName", rs.getString("user_name"));
                m.put("coverImage", rs.getString("home_page_imag"));
                m.put("popularity", rs.getObject("read_count"));
                return m;
            }, ps);
        return FaResult.ok(rows);
    }

    /** 文章点赞（切换）：GET /fa/communities/setArticleZan?infoId= */
    @GetMapping("/setArticleZan")
    public FaResult setArticleZan(@RequestParam String infoId, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null || !infoId.matches("\\d{1,19}")) {
            return FaResult.notLogin("用户未登录");
        }
        int exists = jdbcTemplate.queryForObject(
            "select count(*) from article_like_rel where article_info_id = ? and user_id = ? and del_flag = '0'",
            Integer.class, infoId, uid);
        if (exists > 0) {
            jdbcTemplate.update("delete from article_like_rel where article_info_id = ? and user_id = ?", infoId, uid);
            jdbcTemplate.update("update article_info set like_count = greatest(coalesce(like_count,0) - 1, 0) where id = ?",
                Long.valueOf(infoId));
            return FaResult.ok().message("已取消点赞");
        }
        jdbcTemplate.update("insert into article_like_rel (id, article_info_id, user_id, like_type, create_date, del_flag, tenant_id) values (?,?,?,'article',now(),'0','000000')",
            cn.hutool.core.util.IdUtil.fastSimpleUUID(), infoId, uid);
        jdbcTemplate.update("update article_info set like_count = coalesce(like_count,0) + 1 where id = ?",
            Long.valueOf(infoId));
        return FaResult.ok().message("点赞成功");
    }

    /** 加入收藏：GET /fa/communities/addArticleCollection?infoId= */
    @GetMapping("/addArticleCollection")
    public FaResult addArticleCollection(@RequestParam String infoId, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null || !infoId.matches("\\d{1,19}")) {
            return FaResult.notLogin("用户未登录");
        }
        int exists = jdbcTemplate.queryForObject(
            "select count(*) from article_collection where article_info_id = ? and user_id = ? and del_flag = '0'",
            Integer.class, infoId, uid);
        if (exists == 0) {
            jdbcTemplate.update("insert into article_collection (id, user_id, article_info_id, create_date, del_flag, tenant_id) values (?,?,?,now(),'0','000000')",
                cn.hutool.core.util.IdUtil.fastSimpleUUID(), uid, infoId);
        }
        return FaResult.ok().message("收藏成功");
    }

    /** 取消收藏：GET /fa/communities/delArticleCollection?infoId= */
    @GetMapping("/delArticleCollection")
    public FaResult delArticleCollection(@RequestParam String infoId, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null || !infoId.matches("\\d{1,19}")) {
            return FaResult.notLogin("用户未登录");
        }
        int deleted = jdbcTemplate.update(
            "delete from article_collection where article_info_id = ? and user_id = ?", infoId, uid);
        // 用户口径：后端删 0 行不算成功（区别于"已取消"的幂等成功）
        return deleted > 0 ? FaResult.ok().message("已取消收藏") : FaResult.fail("110000", "取消收藏失败");
    }

    /** 我的收藏：GET /fa/communities/getCollectionArticles */
    @GetMapping("/getCollectionArticles")
    public FaResult getCollectionArticles(@RequestParam(required = false) Integer pageNo,
                                          @RequestParam(required = false) Integer pageSize,
                                          HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        int pn = FaAuth.pageNo(pageNo);
        int ps = FaAuth.pageSize(pageSize, 10);
        Long total = jdbcTemplate.queryForObject(
            "select count(*) from article_collection col join article_info a on a.id::varchar = col.article_info_id "
            + "where col.user_id = ? and col.del_flag = '0' and a.del_flag = '0'", Long.class, uid);
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select cast(a.id as varchar) as info_id, a.article_title, a.user_name, "
            + "coalesce(to_char(a.create_date,'yyyy-mm-dd hh24:mi:ss'), to_char(a.create_time,'yyyy-mm-dd hh24:mi:ss')) as create_date, "
            + "a.home_page_imag, a.read_count, col.create_date as collect_time "
            + "from article_collection col join article_info a on a.id::varchar = col.article_info_id "
            + "where col.user_id = ? and col.del_flag = '0' and a.del_flag = '0' "
            + "order by col.create_date desc limit ? offset ?",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("infoId", rs.getString("info_id"));
                m.put("articleTitle", rs.getString("article_title"));
                m.put("sendUserName", rs.getString("user_name"));
                m.put("createDate", rs.getString("create_date"));
                m.put("coverImage", rs.getString("home_page_imag"));
                m.put("popularity", rs.getObject("read_count"));
                return m;
            }, uid, ps, (long) (pn - 1) * ps);
        return FaResult.ok(rows).page(pn, ps, total == null ? 0 : total);
    }

    /** 浏览人信息：GET /fa/communities/getPopularityVo?infoId= —— 旧口径为裸 Map（code 数字 0） */
    @GetMapping("/getPopularityVo")
    public Map<String, Object> getPopularityVo(@RequestParam String infoId,
                                               @RequestParam(required = false) Integer pageNo,
                                               @RequestParam(required = false) Integer pageSize) {
        int pn = FaAuth.pageNo(pageNo);
        int ps = FaAuth.pageSize(pageSize, 20);
        Map<String, Object> out = new LinkedHashMap<>();
        if (!infoId.matches("\\d{1,19}")) {
            out.put("code", 0);
            out.put("msg", null);
            out.put("data", List.of());
            out.put("count", 0);
            return out;
        }
        Long count = jdbcTemplate.queryForObject(
            "select count(*) from article_popularity_rel where article_info_id = ? and del_flag = '0'",
            Long.class, infoId);
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select p.user_id, coalesce(u.nick_name, u.user_name) as name, u.avatar, "
            + "to_char(p.create_date,'yyyy-mm-dd hh24:mi:ss') as access_time "
            + "from article_popularity_rel p left join sys_user u on u.user_id::varchar = p.user_id "
            + "where p.article_info_id = ? and p.del_flag = '0' order by p.create_date desc limit ? offset ?",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userId", rs.getString("user_id"));
                m.put("name", rs.getString("name"));
                m.put("photo", rs.getObject("avatar"));
                m.put("accessTime", rs.getString("access_time"));
                return m;
            }, infoId, ps, (long) (pn - 1) * ps);
        // 与旧一致：code 数字 0、data/count 键
        out.put("code", 0);
        out.put("msg", null);
        out.put("data", rows);
        out.put("count", count == null ? 0 : count);
        return out;
    }

    /** 关键字搜索：GET /fa/communities/getArticleByKeyWork —— 复用列表查询（旧同款 SQL 条件） */
    @GetMapping("/getArticleByKeyWork")
    public FaResult getArticleByKeyWork(@RequestParam(required = false) String keyWork,
                                        @RequestParam(required = false) Integer pageNo,
                                        @RequestParam(required = false) Integer pageSize,
                                        HttpServletRequest request) {
        return getArticleList(null, null, null, null, null, keyWork, null, "1", pageNo, pageSize, request);
    }

    // ==================== 私有工具 ====================

    /** 单行 camel 化（getArticle 用 a.* 的 ResultSet） */
    private static Map<String, Object> camelOne(java.sql.ResultSet rs) throws java.sql.SQLException {
        return FaSql.rowToCamelMap(rs);
    }

    /** 富文本正文 → 摘要（去标签、去 &nbsp;、截 100 字，对齐旧 contentSummary） */
    private static String plainSummary(String html) {
        String plain = html.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").trim();
        return plain.length() <= 100 ? plain : plain.substring(0, 100);
    }
}
