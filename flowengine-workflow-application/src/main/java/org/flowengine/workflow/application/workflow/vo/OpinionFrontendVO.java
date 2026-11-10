package org.flowengine.workflow.application.workflow.vo;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 审批意见前端VO - 字段名严格对齐 ruoyi-plus-soybean-master FlowOpinionItem / FlowAttachment 接口契约。
 *
 * 20260729-新增：OpinionVO（后端Service用）和 FlowOpinionItem（前端 TypeScript 接口）
 * 字段名完全不同，本 VO 负责把后端 OpinionPO 转成前端能直接渲染的格式：
 *   - userName   → username
 *   - startTime  → startime
 *   - postTime   → postime
 *   - spendTime  → 计算 postTime - createTime（如果能拿到 step 开始时间，则更好；这里用 createTime 兜底）
 *   - photo      → 暂时为空（后端未维护用户头像 URL，待 sys_user 表 join 后补充）
 *   - autographPhoto → 同上（签署图）
 *   - starNum / starAlias / starAliasColor → 暂留空（评分系统未接入）
 *   - attachments（String JSON）→ FlowAttachment[] 数组结构
 */
@Data
public class OpinionFrontendVO {

    /** 意见主键，前端列表 v-for key 用 */
    @JsonProperty("id")
    private String id;

    /** 用户名（前端 FormBody 渲染 {{ opi.username }}） */
    @JsonProperty("username")
    private String username;

    /** 部门 */
    @JsonProperty("department")
    private String department;

    /**
     * 所属公司（20261110-chenweihua 新增）。
     * <p>前端意见列表按「公司 · 部门 · 职位」展示；sys_user 的部门列实测为空，
     * 现由 SysUserProfileGateway 从 sys_dept 部门树补齐。
     */
    @JsonProperty("companyName")
    private String companyName;

    /**
     * 职位/岗位（20261110-chenweihua 新增）。
     * <p>来源 sys_user_post → sys_post.post_name；没有分配岗位时为空，前端不显示该段。
     */
    @JsonProperty("postName")
    private String postName;

    /** 用户头像 URL（为空时前端不渲染头像，不再使用默认头像占位） */
    @JsonProperty("photo")
    private String photo;

    /** 意见内容 */
    @JsonProperty("content")
    private String content;

    /** 开始时间（前端拼写 startime，少一个 t，照原样给） */
    @JsonProperty("startime")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startime;

    /** 提交时间（前端拼写 postime） */
    @JsonProperty("postime")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime postime;

    /** 耗时（秒）- 自动从 postime - startime 计算 */
    @JsonProperty("spendTime")
    private String spendTime;

    /** 评分数量（暂留 0，等接入评分系统） */
    @JsonProperty("starNum")
    private Integer starNum;

    /** 评分别名（暂留空） */
    @JsonProperty("starAlias")
    private String starAlias;

    /** 评分别名颜色（暂留默认蓝） */
    @JsonProperty("starAliasColor")
    private String starAliasColor;

    /** 审批结果（1=同意 / 2=不同意） */
    @JsonProperty("approvalResult")
    private Integer approvalResult;

    /** 强制提交状态（1=会签强制提交） */
    @JsonProperty("forceStatus")
    private Integer forceStatus;

    /** 意见类型（1=正常 2=补交 3=已跳过补交） */
    @JsonProperty("opinionType")
    private Integer opinionType;

    /** 用户签名图（暂未维护） */
    @JsonProperty("autographPhoto")
    private String autographPhoto;

    /** 附件（前端要结构化数组，后端 attachments 是 JSON 字符串，这里解析为 List<FlowAttachmentVO>） */
    @JsonProperty("attachments")
    private List<FlowAttachmentVO> attachments;

    /**
     * 简易附件 VO - 仅前端意见列表需要的核心字段
     */
    @Data
    public static class FlowAttachmentVO {
        @JsonProperty("id")
        private String id;
        @JsonProperty("fileId")
        private String fileId;
        @JsonProperty("fileName")
        private String fileName;
        /**
         * 20261110-chenweihua：前端提交意见时落库的附件 JSON 用的是 {url, name}，
         * 而本 VO 历史字段名是 {fileurl, filename}。加 @JsonAlias 让两种键名都能解析，
         * 否则新上传的附件在意见列表里取不到地址和文件名（表现为"提交后没有附件"）。
         */
        @JsonAlias({"url"})
        @JsonProperty("fileurl")
        private String fileurl;
        @JsonAlias({"name"})
        @JsonProperty("filename")
        private String filename;
        @JsonProperty("fileSize")
        private Long fileSize;
    }
}
