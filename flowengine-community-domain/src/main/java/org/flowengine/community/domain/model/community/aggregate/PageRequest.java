package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 领域分页请求。
 *
 * <p>引入原因：原 application 直接 new MyBatis-Plus Page 传给 Mapper，
 * 分页插件类型因此泄漏到领域端口。这里用纯 POJO 承接 pageNo/pageSize，
 * 由 infrastructure 适配器转换成 MyBatis Page，领域与上层不再依赖分页插件。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageRequest {

    private int pageNo;

    private int pageSize;
}
