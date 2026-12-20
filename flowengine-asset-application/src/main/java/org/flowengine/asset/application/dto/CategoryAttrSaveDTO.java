package org.flowengine.asset.application.dto;

public record CategoryAttrSaveDTO(String id, String attrKey, String attrName, String attrType,
                                  String options, String isRequired, String defaultValue,
                                  String validationRule, String unit, String isSearchable,
                                  String isUnique, Integer sortOrder, Integer revision) {
}
