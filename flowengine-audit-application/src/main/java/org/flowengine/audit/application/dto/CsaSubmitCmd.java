package org.flowengine.audit.application.dto;

import java.util.List;

/**
 * CSA 任务提交 / 草稿保存入参。
 */
public record CsaSubmitCmd(
        List<CsaResponseItem> responses
) {
}
