package org.flowengine.community.web.oa;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.flowengine.domain.model.common.PageResult;

/**
 * OA 响应分页外形兼容器（M4 community 批）。
 *
 * <p>这些接口的历史 JSON 契约就是 MyBatis-Plus Page 实例的直接序列化
 * （records/total/size/current/pages 等键）。域端口纯化后端口返回全仓唯一
 * PageResult，控制器在出口处按「与实现侧同款配方」重建 Page：
 * 相同构造器 new Page&lt;&gt;(current,size) + setTotal + setRecords，
 * 同类型同字段同取值，序列化键集与取值逐字不变，仅解除 domain 对 MP 的编译期依赖。
 */
public final class OaPageCompat {

    private OaPageCompat() {
    }

    /** 用端口返回的 PageResult 重建序列化外形逐字一致的 MP Page。 */
    @SuppressWarnings("unchecked")
    public static Page<Object> toMpPage(PageResult<?> pr) {
        Page<Object> page = new Page<>(pr.getPageNum(), pr.getPageSize());
        page.setTotal(pr.getTotal());
        page.setRecords((List<Object>) pr.getRows());
        return page;
    }
}
