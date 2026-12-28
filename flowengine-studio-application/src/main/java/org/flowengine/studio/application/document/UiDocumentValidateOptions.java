package org.flowengine.studio.application.document;

import java.util.Map;
import java.util.Set;

/**
 * STUDIO-AI-03-WP2：文档校验选项（与前端 WP1 UiDocumentValidateOptions 同口径）。
 * 20261227-chenweihua
 */
public final class UiDocumentValidateOptions {

    public static final String CATALOG_POLICY_TOLERANT = "tolerant";
    public static final String CATALOG_POLICY_STRICT = "strict";
    public static final String CATALOG_POLICY_OFF = "off";

    private String schemaPath;
    private String catalogPolicy = CATALOG_POLICY_TOLERANT;
    private String catalogPath;
    private Set<String> catalogTypes;
    private Map<String, Map<String, String>> catalogProps;
    private boolean strictReferences;
    private UiDocumentLibraryContext library;
    private int maxIssues = JsonSchemaValidator.DEFAULT_MAX_ISSUES;

    public static UiDocumentValidateOptions defaults() {
        return new UiDocumentValidateOptions();
    }

    public UiDocumentValidateOptions schemaPath(String value) {
        this.schemaPath = value;
        return this;
    }

    public String schemaPath() {
        return schemaPath;
    }

    /** tolerant（默认）/ strict / off */
    public UiDocumentValidateOptions catalogPolicy(String value) {
        this.catalogPolicy = value;
        return this;
    }

    public String catalogPolicy() {
        return catalogPolicy == null ? CATALOG_POLICY_TOLERANT : catalogPolicy;
    }

    public UiDocumentValidateOptions catalogPath(String value) {
        this.catalogPath = value;
        return this;
    }

    public String catalogPath() {
        return catalogPath;
    }

    public UiDocumentValidateOptions catalogTypes(Set<String> value) {
        this.catalogTypes = value;
        return this;
    }

    public Set<String> catalogTypes() {
        return catalogTypes;
    }

    public UiDocumentValidateOptions catalogProps(Map<String, Map<String, String>> value) {
        this.catalogProps = value;
        return this;
    }

    public Map<String, Map<String, String>> catalogProps() {
        return catalogProps;
    }

    public UiDocumentValidateOptions strictReferences(boolean value) {
        this.strictReferences = value;
        return this;
    }

    public boolean strictReferences() {
        return strictReferences;
    }

    public UiDocumentValidateOptions library(UiDocumentLibraryContext value) {
        this.library = value;
        return this;
    }

    public UiDocumentLibraryContext library() {
        return library;
    }

    public UiDocumentValidateOptions maxIssues(int value) {
        this.maxIssues = value;
        return this;
    }

    public int maxIssues() {
        return maxIssues;
    }
}
