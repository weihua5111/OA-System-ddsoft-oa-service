package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 栏目/分类名称引用（domain 模型）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoNameRef {

    private Long id;

    private String name;
}
