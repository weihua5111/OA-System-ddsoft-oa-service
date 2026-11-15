package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 20261115-chenweihua
 * 监测场景（契约 Scene）。followed 是<b>按当前登录用户</b>关注的场景，不是演示态常量。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "监测场景")
public class IndScene {

    private String id;

    private String name;

    private String domain;

    private String cat;

    private String level;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer visits;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer applies;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer favorites;

    /** 当前用户是否已关注 */
    private Boolean followed;

    private Boolean perm;

    /** 关联指标 id 列表 */
    private List<String> indicators;
}
