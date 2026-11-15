package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 通知公告（契约 NoticeItem）。按公告日期倒序返回。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "通知公告")
public class IndNoticeItem {

    private String id;

    private String type;

    private String text;

    private String date;
}
