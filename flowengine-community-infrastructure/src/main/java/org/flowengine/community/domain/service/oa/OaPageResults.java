package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;

/**
 * OA 分页端口纯化适配器（M4 community 批）：
 * 仓储/领域服务端口不再向外暴露 MyBatis-Plus IPage，统一转为全仓唯一
 * PageResult（rows/total/pageNum/pageSize）。
 *
 * <p>pageNum/pageSize 取自 Page 实例本身（current/size）而非入参——
 * 个别实现会对 pageSize 做上限钳制（如合同台账 clampSize），必须把"实际生效"
 * 的分页参数带回调用方，供 api 侧逐字重建同外形 Page 保持响应 JSON 契约不变。
 */
final class OaPageResults {

    private OaPageResults() {
    }

    @SuppressWarnings("unchecked")
    static PageResult<Object> from(IPage<?> page) {
        return PageResult.of((java.util.List<Object>) page.getRecords(),
                page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    static <T> PageResult<T> fromTyped(IPage<T> page) {
        return PageResult.of(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize());
    }
}
