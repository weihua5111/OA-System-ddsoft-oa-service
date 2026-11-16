package org.flowengine.dataquery.application.dto;

import java.io.Serializable;
import java.util.List;

/**
 * 公开查询页首屏出参。
 *
 * <p>20261116-chenweihua：停用 / 过期 / 需登录都在这里以布尔标记返回，
 * **不抛异常** —— 页面要把「已停用」「已过查询截止时间」整页渲染出来（用户要求），
 * GET 就抛错的话前端只能显示一个 toast，看不到整页状态。
 */
public record OpenConfigVO(String sysName,
                           String logoUrl,
                           String promptText,
                           boolean enabled,
                           boolean expired,
                           boolean needLogin,
                           Integer remaining,
                           List<ColumnVO> queryColumns) implements Serializable {
}
