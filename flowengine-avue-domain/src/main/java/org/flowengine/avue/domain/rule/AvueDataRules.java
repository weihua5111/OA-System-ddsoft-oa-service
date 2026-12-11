package org.flowengine.avue.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Avue 数据执行器的纯规则（无状态、无 IO、可单测）。
 * <p>
 * 依赖 / 被依赖 / 约束：只依赖 JDK 与 common.core；被 AvueDataService 委托；
 * 不碰仓储、登录上下文、JdbcTemplate 与 SQL 拼装——那些编排留在应用层。
 * 文案与判定口径自应用层逐字收进，前端契约零变化。
 */
public final class AvueDataRules {

    private AvueDataRules() {
    }

    /** 行ID解析：空白与格式错误两段文案，trim 后按 long 解析（20261212 自 AvueDataService 收进） */
    public static long parseRowId(String rowId) {
        if (StringUtils.isBlank(rowId)) {
            throw new ServiceException("数据ID不能为空");
        }
        try {
            return Long.parseLong(rowId.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("数据ID格式错误");
        }
    }

    /** LIKE 字面量转义：先转义反斜杠，再转义 % 与 _，与 SQL 的 ESCAPE '\' 配套 */
    public static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 数值判定：能按 BigDecimal 解析即数值（搜索时数值列走等值比较，避免隐式转换索引失效） */
    public static boolean isNumeric(String text) {
        try {
            new BigDecimal(text);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 提交数据里的流程标题（_title 系统键）：缺失落 null，非字符串 toString */
    public static String resolveTitle(Map<String, Object> data) {
        Object title = data.get("_title");
        return title == null ? null : title.toString();
    }

    /** 自由流用户列表解析：非列表落空列表，null 元素剔除，其余 toString */
    public static List<String> resolveUsers(Object value) {
        if (value instanceof List<?> list) {
            List<String> users = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item != null) {
                    users.add(item.toString());
                }
            }
            return users;
        }
        return List.of();
    }
}