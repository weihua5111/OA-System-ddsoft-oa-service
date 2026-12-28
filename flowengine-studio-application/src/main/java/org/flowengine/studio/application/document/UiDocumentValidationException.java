package org.flowengine.studio.application.document;

import java.util.List;

/**
 * STUDIO-AI-03-WP2：保存写前校验失败异常（与前端 WP1 UiDocumentValidationError 同口径）。
 * 20261227-chenweihua
 */
public class UiDocumentValidationException extends RuntimeException {

    private final List<UiDocumentIssue> issues;

    public UiDocumentValidationException(List<UiDocumentIssue> issues) {
        super(buildMessage(issues));
        this.issues = List.copyOf(issues);
    }

    public List<UiDocumentIssue> issues() {
        return issues;
    }

    private static String buildMessage(List<UiDocumentIssue> issues) {
        if (issues == null || issues.isEmpty()) {
            return "UI Document v2 校验未通过";
        }
        UiDocumentIssue first = issues.get(0);
        String suffix = "：" + first.path() + " " + first.message()
                + (issues.size() > 1 ? " 等 " + issues.size() + " 项" : "");
        return "UI Document v2 校验未通过" + suffix;
    }
}
