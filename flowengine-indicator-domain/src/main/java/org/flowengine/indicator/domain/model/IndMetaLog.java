package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 操作日志（契约 MetaLog）。写操作必须留痕（任务书 §7.4），读时按时间倒序。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "操作日志")
public class IndMetaLog {

    private String time;

    private String user;

    private String action;

    private String ip;
}
