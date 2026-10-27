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
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa知识库栏目（自 srjeeping KnowledgeApiController / KnowledgeController 迁移）。
 * 数据源为已有 knowledge_column 表（PG，列名与旧后台一致）。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaKnowledgeController {

    private final JdbcTemplate jdbcTemplate;

    /** 栏目列表（公开口径）：POST /fa/knowledge/listColumnData，body {pageNo,pageSize,name,moduleId} */
    @PostMapping({"/knowledge/listColumnData", "/admin/knowledge/listColumn"})
    public FaResult listColumnData(@RequestBody(required = false) Map<String, Object> body,
                                   HttpServletRequest request) {
        Map<String, Object> b = body == null ? Map.of() : body;
        int pageNo = FaAuth.pageNo(asInt(b.get("pageNo")));
        int pageSize = FaAuth.pageSize(asInt(b.get("pageSize")), 100);

        StringBuilder sql = new StringBuilder("select * from knowledge_column where del_flag = '0'");
        List<Object> args = new ArrayList<>();
        Object name = b.get("name");
        if (name != null && !String.valueOf(name).isBlank()) {
            sql.append(" and name ilike ?");
            args.add("%" + name + "%");
        }
        Object moduleId = b.get("moduleId");
        if (moduleId != null && !String.valueOf(moduleId).isBlank()) {
            sql.append(" and module_id = ?");
            args.add(String.valueOf(moduleId));
        }
        // 旧后台口径：data 直接是栏目数组（findColumnVoList 的 List），
        // pageNo/pageSize/totalCount 平铺在响应顶层（KnowledgeApiController.listColumnData 同款 Result.set 三件套）
        Long total = jdbcTemplate.queryForObject(
            "select count(*) from knowledge_column where del_flag = '0'", Long.class);
        List<Map<String, Object>> rows = jdbcTemplate.query(
            sql + " order by sort asc limit ? offset ?", (rs, i) -> FaSql.rowToCamelMap(rs),
            leafPatched(args, pageSize, (long) (pageNo - 1) * pageSize));
        return FaResult.ok(rows).page(pageNo, pageSize, total == null ? 0 : total);
    }

    /** 栏目详情：GET|POST /fa/admin/knowledge/formColumn?id= */
    @RequestMapping(value = "/admin/knowledge/formColumn", method = {RequestMethod.GET, RequestMethod.POST})
    public FaResult formColumn(@RequestParam(required = false) String id,
                               HttpServletRequest request) {
        String columnId = id != null ? id : request.getParameter("id");
        if (columnId == null || columnId.isBlank()) {
            return FaResult.fail("110000", "栏目ID不能为空");
        }
        Map<String, Object> row = jdbcTemplate.query(
            "select * from knowledge_column where id = ? and del_flag = '0'",
            rs -> rs.next() ? FaSql.rowToCamelMap(rs) : null, columnId);
        return row == null ? FaResult.fail("110000", "栏目不存在") : FaResult.ok(row);
    }

    private static Integer asInt(Object v) {
        if (v == null) {
            return null;
        }
        try {
            return Integer.valueOf(String.valueOf(v));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Object[] leafPatched(List<Object> base, Object... tail) {
        Object[] out = new Object[base.size() + tail.length];
        for (int i = 0; i < base.size(); i++) {
            out[i] = base.get(i);
        }
        System.arraycopy(tail, 0, out, base.size(), tail.length);
        return out;
    }
}
