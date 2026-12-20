package org.flowengine.asset.application.vo;

import lombok.Data;

import java.util.List;

@Data
public class CodeRuleVO {
    private String id;
    private List<?> segments;
    private Integer revision;
}
